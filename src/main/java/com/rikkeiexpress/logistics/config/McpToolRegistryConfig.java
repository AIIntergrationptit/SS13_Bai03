package com.rikkeiexpress.logistics.config;

import com.rikkeiexpress.logistics.tool.ArchiveRequest;
import com.rikkeiexpress.logistics.tool.ArchiveResponse;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.*;
import java.util.function.Function;

/**
 * Unified Multi-Server & Custom Tool Registry Configuration.
 * Combines Postgres MCP Server, FileSystem MCP Server, and internal Custom Java Tools.
 * Resolves Tool Name Collisions via Namespace Prefixing.
 */
@Configuration
public class McpToolRegistryConfig {

    private static final Logger log = LoggerFactory.getLogger(McpToolRegistryConfig.class);

    public record ToolDescriptor(
            String namespacedName,
            String originalName,
            String description,
            String serverSource,
            Object handler
    ) {}

    /**
     * Unified Tool Registry Bean.
     * Injects postgresMcpClient, filesystemMcpClient, and archiveOldLogsTool.
     * Applies Namespacing to resolve Tool Name Collisions:
     * - postgres_ : Postgres MCP Tools (e.g. postgres_query)
     * - fs_       : FileSystem MCP Tools (e.g. fs_read_file, fs_list_directory)
     * - custom_   : Internal Java Custom Tools (e.g. custom_archiveOldLogsTool)
     */
    @Bean(name = "unifiedToolRegistry")
    public Map<String, ToolDescriptor> unifiedToolRegistry(
            @Qualifier("postgresMcpClient") McpSyncClient postgresClient,
            @Qualifier("filesystemMcpClient") McpSyncClient filesystemClient,
            @Qualifier("archiveOldLogsTool") Function<ArchiveRequest, ArchiveResponse> archiveTool) {

        Map<String, ToolDescriptor> registry = new LinkedHashMap<>();

        log.info("[McpToolRegistry] Initializing Unified Multi-Server Tool Registry...");

        // 1. Register Postgres MCP Server Tools with "postgres_" prefix
        try {
            McpSchema.ListToolsResult pgTools = postgresClient.listTools();
            if (pgTools != null && pgTools.tools() != null) {
                for (McpSchema.Tool tool : pgTools.tools()) {
                    String namespacedName = "postgres_" + tool.name();
                    ToolDescriptor descriptor = new ToolDescriptor(
                            namespacedName,
                            tool.name(),
                            tool.description(),
                            "Postgres MCP Server",
                            postgresClient
                    );
                    registry.put(namespacedName, descriptor);
                    log.info("[Tool Registered] Source: Postgres MCP Server | Name: '{}' (Original: '{}')", 
                            namespacedName, tool.name());
                }
            }
        } catch (Exception e) {
            log.error("[Tool Registry Error] Failed to load Postgres MCP tools: {}", e.getMessage());
        }

        // 2. Register FileSystem MCP Server Tools with "fs_" prefix
        try {
            McpSchema.ListToolsResult fsTools = filesystemClient.listTools();
            if (fsTools != null && fsTools.tools() != null) {
                for (McpSchema.Tool tool : fsTools.tools()) {
                    String namespacedName = "fs_" + tool.name();
                    ToolDescriptor descriptor = new ToolDescriptor(
                            namespacedName,
                            tool.name(),
                            tool.description(),
                            "FileSystem MCP Server",
                            filesystemClient
                    );
                    registry.put(namespacedName, descriptor);
                    log.info("[Tool Registered] Source: FileSystem MCP Server | Name: '{}' (Original: '{}')", 
                            namespacedName, tool.name());
                }
            }
        } catch (Exception e) {
            log.error("[Tool Registry Error] Failed to load FileSystem MCP tools: {}", e.getMessage());
        }

        // 3. Register Custom Internal Java Function Tool with "custom_" prefix
        String customToolName = "custom_archiveOldLogsTool";
        ToolDescriptor customDescriptor = new ToolDescriptor(
                customToolName,
                "archiveOldLogsTool",
                "Compresses old .log files into a .zip archive and deletes originals to free space.",
                "Custom Java Function Bean",
                archiveTool
        );
        registry.put(customToolName, customDescriptor);
        log.info("[Tool Registered] Source: Custom Java Tool | Name: '{}'", customToolName);

        log.info("=======================================================================");
        log.info(" Unified Tool Registry Initialization Completed! Total Tools Loaded: {}", registry.size());
        log.info(" Tool Name Collision Handling Strategy: Namespace Prefixing (postgres_*, fs_*, custom_*)");
        log.info("=======================================================================");

        return registry;
    }
}
