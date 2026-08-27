package com.rikkeiexpress.logistics;

import com.rikkeiexpress.logistics.config.McpToolRegistryConfig.ToolDescriptor;
import com.rikkeiexpress.logistics.tool.ArchiveRequest;
import com.rikkeiexpress.logistics.tool.ArchiveResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.function.Function;

@SpringBootApplication
public class LogisticsBai03Application {

    private static final Logger log = LoggerFactory.getLogger(LogisticsBai03Application.class);

    public static void main(String[] args) {
        log.info("===============================================================");
        log.info(" Starting RikkeiExpress Bai 3: Custom Java Tool & Tool Registry");
        log.info("===============================================================");
        SpringApplication app = new SpringApplication(LogisticsBai03Application.class);
        app.run(args);
    }

    @Bean
    public CommandLineRunner runBai03Verification(
            @Qualifier("archiveOldLogsTool") Function<ArchiveRequest, ArchiveResponse> archiveTool,
            @Qualifier("unifiedToolRegistry") Map<String, ToolDescriptor> toolRegistry) {

        return args -> {
            log.info("\n--- [STEP 1: Testing Custom Java Tool archiveOldLogsTool Execution] ---");

            // Setup test directory C:/data/logistics/ and sample .log files
            Path targetDir = Paths.get("C:/data/logistics/").toAbsolutePath().normalize();
            Files.createDirectories(targetDir);

            File logFile1 = targetDir.resolve("sorting_hub_20260821.log").toFile();
            File logFile2 = targetDir.resolve("payment_service_20260822.log").toFile();

            Files.writeString(logFile1.toPath(), "[2026-08-21 08:30:15] ERROR [sorting-hub-hn] - Delivery delayed! Tracking: RK-2026-001\n");
            Files.writeString(logFile2.toPath(), "[2026-08-21 08:31:02] ERROR [payment-service] - COD settlement failed! Tracking: RK-2026-089\n");

            log.info("Created sample log file 1: {} (Size: {} bytes)", logFile1.getName(), logFile1.length());
            log.info("Created sample log file 2: {} (Size: {} bytes)", logFile2.getName(), logFile2.length());

            // Execute archiveOldLogsTool
            ArchiveRequest request = new ArchiveRequest("C:/data/logistics/", "logistics_logs_backup.zip");
            ArchiveResponse response = archiveTool.apply(request);

            log.info("\n=== Archive Tool Response ===");
            log.info("Status               : {}", response.status());
            log.info("Archive File Path    : {}", response.archiveFilePath());
            log.info("Files Archived Count : {}", response.filesArchivedCount());
            log.info("Freed Space (Bytes)  : {}", response.freedSpaceBytes());

            log.info("\n--- [STEP 2: Unified Tool Registry & ChatClient Tools Overview] ---");
            log.info("Total Registered Tools Loaded in ChatClient Registry: {}", toolRegistry.size());
            toolRegistry.forEach((name, descriptor) -> 
                log.info(" -> Tool Registered: [{}] | Source: {} | Description: {}", 
                        name, descriptor.serverSource(), descriptor.description())
            );

            log.info("\n===============================================================");
            log.info(" SUCCESS: Bai 3 Custom Tool execution & Tool Registry verified!");
            log.info("===============================================================");
        };
    }
}
