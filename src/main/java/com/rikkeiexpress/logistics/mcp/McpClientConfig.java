package com.rikkeiexpress.logistics.mcp;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.ServerParameters;
import io.modelcontextprotocol.client.transport.StdioClientTransport;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import jakarta.annotation.PreDestroy;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Configuration
public class McpClientConfig {

    private static final Logger log = LoggerFactory.getLogger(McpClientConfig.class);

    private final List<McpSyncClient> registeredClients = new ArrayList<>();

    @Value("${mcp.servers.postgres.connection-string:postgresql://postgres:postgres@localhost:5432/rikkei_logistics_db}")
    private String postgresDbUrl;

    @Value("${mcp.servers.filesystem.path:C:/data/logistics/}")
    private String rawFilesystemPath;

    @Bean
    @Primary
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        return mapper;
    }

    public static String normalizeWindowsPath(String rawPath) {
        if (rawPath == null || rawPath.isBlank()) {
            return rawPath;
        }
        String normalized = rawPath.replace('\\', '/').replaceAll("/{2,}", "/");
        File file = new File(normalized);
        try {
            normalized = file.getCanonicalPath().replace('\\', '/');
        } catch (IOException e) {
            log.warn("Could not resolve canonical path for {}", rawPath);
        }
        return normalized;
    }

    @Bean(name = "postgresMcpClient")
    public McpSyncClient postgresMcpClient(ObjectMapper mapper) {
        log.info("[MCP Client] Initializing Postgres MCP Client...");
        boolean isWindows = System.getProperty("os.name").toLowerCase().contains("win");
        ServerParameters params = isWindows ?
                ServerParameters.builder("cmd.exe").args("/c", "npx.cmd", "-y", "@modelcontextprotocol/server-postgres", postgresDbUrl).build() :
                ServerParameters.builder("npx").args("-y", "@modelcontextprotocol/server-postgres", postgresDbUrl).build();

        StdioClientTransport transport = new StdioClientTransport(params, mapper);
        McpSyncClient client = McpClient.sync(transport)
                .requestTimeout(Duration.ofSeconds(20))
                .clientInfo(new McpSchema.Implementation("RikkeiExpress-PostgresClient", "1.0.0"))
                .build();

        try {
            client.initialize();
            log.info("[MCP Client] Postgres MCP Client initialized!");
            registeredClients.add(client);
        } catch (Exception e) {
            log.error("Postgres MCP Client initialization failed: {}", e.getMessage());
        }

        return client;
    }

    @Bean(name = "filesystemMcpClient")
    public McpSyncClient filesystemMcpClient(ObjectMapper mapper) {
        log.info("[MCP Client] Initializing FileSystem MCP Client...");
        String normalizedPath = normalizeWindowsPath(rawFilesystemPath);
        boolean isWindows = System.getProperty("os.name").toLowerCase().contains("win");
        ServerParameters params = isWindows ?
                ServerParameters.builder("cmd.exe").args("/c", "npx.cmd", "-y", "@modelcontextprotocol/server-filesystem", normalizedPath).build() :
                ServerParameters.builder("npx").args("-y", "@modelcontextprotocol/server-filesystem", normalizedPath).build();

        StdioClientTransport transport = new StdioClientTransport(params, mapper);
        McpSyncClient client = McpClient.sync(transport)
                .requestTimeout(Duration.ofSeconds(20))
                .clientInfo(new McpSchema.Implementation("RikkeiExpress-FileSystemClient", "1.0.0"))
                .build();

        try {
            client.initialize();
            log.info("[MCP Client] FileSystem MCP Client initialized!");
            registeredClients.add(client);
        } catch (Exception e) {
            log.error("FileSystem MCP Client initialization failed: {}", e.getMessage());
        }

        return client;
    }

    @PreDestroy
    public void cleanupOrphanedProcesses() {
        log.info("[MCP Shutdown] Cleaning up subprocesses...");
        registeredClients.forEach(c -> { try { c.close(); } catch (Exception ignored) {} });
        try {
            ProcessHandle.current().children().forEach(child -> {
                child.descendants().forEach(ProcessHandle::destroyForcibly);
                child.destroyForcibly();
            });
        } catch (Exception ignored) {}
    }
}
