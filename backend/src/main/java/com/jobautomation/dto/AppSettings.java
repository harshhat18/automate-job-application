package com.jobautomation.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record AppSettings(
        @NotNull @Pattern(regexp = "review|auto") String reviewMode,
        @NotNull @Min(0) @Max(100) Integer scoreThreshold,
        @NotNull @Min(0) Integer capAts,
        @NotNull Boolean dryRun,
        @NotNull String searchQueries,
        @NotNull String sheetId) {
}
