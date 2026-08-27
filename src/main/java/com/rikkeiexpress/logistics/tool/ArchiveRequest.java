package com.rikkeiexpress.logistics.tool;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * DTO Request for custom archiveOldLogsTool.
 */
public record ArchiveRequest(
        @JsonProperty(required = true)
        @JsonPropertyDescription("The directory path containing raw .log files to archive (e.g. C:/data/logistics/)")
        String logDirectoryPath,

        @JsonProperty(required = true)
        @JsonPropertyDescription("The desired output zip archive filename (e.g. logistics_logs_202608.zip)")
        String archiveZipName
) {}
