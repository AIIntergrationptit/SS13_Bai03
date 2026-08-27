package com.rikkeiexpress.logistics.tool;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * DTO Response for custom archiveOldLogsTool.
 */
public record ArchiveResponse(
        @JsonProperty("archiveFilePath") String archiveFilePath,
        @JsonProperty("filesArchivedCount") int filesArchivedCount,
        @JsonProperty("freedSpaceBytes") long freedSpaceBytes,
        @JsonProperty("status") String status
) {}
