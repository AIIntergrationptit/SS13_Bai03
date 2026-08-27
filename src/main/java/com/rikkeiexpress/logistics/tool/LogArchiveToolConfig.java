package com.rikkeiexpress.logistics.tool;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Description;

import java.io.*;
import java.nio.file.*;
import java.util.List;
import java.util.function.Function;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Spring Configuration exposing internal Java Custom Tool: archiveOldLogsTool.
 */
@Configuration
public class LogArchiveToolConfig {

    private static final Logger log = LoggerFactory.getLogger(LogArchiveToolConfig.class);
    private static final String DEFAULT_ARCHIVE_DIR = "C:/data/logistics/archives/";

    /**
     * Custom Java Tool: archiveOldLogsTool
     * Compresses all .log files in a specified directory into a .zip file under C:/data/logistics/archives/
     * and deletes the original log files to free up disk space.
     */
    @Bean(name = "archiveOldLogsTool")
    @Description("Compresses old .log files in a directory into a .zip archive and deletes original log files to free up disk space.")
    public Function<ArchiveRequest, ArchiveResponse> archiveOldLogsTool() {
        return request -> {
            log.info("[Custom Tool: archiveOldLogsTool] Invoked with request: {}", request);

            if (request == null || request.logDirectoryPath() == null || request.logDirectoryPath().isBlank()) {
                log.error("[Custom Tool Error] Invalid request parameters.");
                return new ArchiveResponse(null, 0, 0, "FAILED: Log directory path is required");
            }

            Path sourceDirPath = Paths.get(request.logDirectoryPath()).toAbsolutePath().normalize();
            if (!Files.exists(sourceDirPath) || !Files.isDirectory(sourceDirPath)) {
                log.error("[Custom Tool Error] Source directory does not exist: {}", sourceDirPath);
                return new ArchiveResponse(null, 0, 0, "FAILED: Source directory not found: " + sourceDirPath);
            }

            String zipFileName = (request.archiveZipName() != null && !request.archiveZipName().isBlank())
                    ? request.archiveZipName()
                    : "logistics_archive_" + System.currentTimeMillis() + ".zip";

            if (!zipFileName.endsWith(".zip")) {
                zipFileName += ".zip";
            }

            // Ensure destination archives directory exists (C:/data/logistics/archives/)
            Path archiveDirPath = Paths.get(DEFAULT_ARCHIVE_DIR).toAbsolutePath().normalize();
            try {
                Files.createDirectories(archiveDirPath);
            } catch (IOException e) {
                log.error("[Custom Tool Error] Failed to create archives directory: {}", archiveDirPath, e);
                return new ArchiveResponse(null, 0, 0, "FAILED: Could not create archives directory: " + e.getMessage());
            }

            Path targetZipPath = archiveDirPath.resolve(zipFileName);
            log.info("[Custom Tool] Target zip destination: {}", targetZipPath);

            int filesArchivedCount = 0;
            long freedSpaceBytes = 0;

            try {
                // Find all .log files in source directory
                List<Path> logFiles;
                try (var stream = Files.list(sourceDirPath)) {
                    logFiles = stream.filter(p -> Files.isRegularFile(p) && p.toString().endsWith(".log")).toList();
                }

                if (logFiles.isEmpty()) {
                    log.info("[Custom Tool] No .log files found in directory: {}", sourceDirPath);
                    return new ArchiveResponse(targetZipPath.toString(), 0, 0, "NO_FILES_FOUND");
                }

                log.info("[Custom Tool] Found {} .log files to archive.", logFiles.size());

                // Compress files into ZipOutputStream
                try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(targetZipPath.toFile()))) {
                    for (Path logFile : logFiles) {
                        long fileSize = Files.size(logFile);
                        freedSpaceBytes += fileSize;

                        ZipEntry entry = new ZipEntry(logFile.getFileName().toString());
                        zos.putNextEntry(entry);

                        try (InputStream is = new FileInputStream(logFile.toFile())) {
                            is.transferTo(zos);
                        }
                        zos.closeEntry();
                        filesArchivedCount++;
                        log.info("[Custom Tool] Added file to zip: {} ({} bytes)", logFile.getFileName(), fileSize);
                    }
                }

                // Delete original log files after successful zip creation
                for (Path logFile : logFiles) {
                    try {
                        Files.delete(logFile);
                        log.info("[Custom Tool] Deleted original log file: {}", logFile.getFileName());
                    } catch (IOException e) {
                        log.warn("[Custom Tool Warning] Failed to delete original log file: {}", logFile, e);
                    }
                }

                log.info("[Custom Tool Success] Archived {} files, freed {} bytes. Zip created at: {}",
                        filesArchivedCount, freedSpaceBytes, targetZipPath);

                return new ArchiveResponse(targetZipPath.toString(), filesArchivedCount, freedSpaceBytes, "SUCCESS");

            } catch (Exception e) {
                log.error("[Custom Tool Error] Failed during archiving operation: {}", e.getMessage(), e);
                return new ArchiveResponse(null, filesArchivedCount, freedSpaceBytes, "FAILED: " + e.getMessage());
            }
        };
    }
}
