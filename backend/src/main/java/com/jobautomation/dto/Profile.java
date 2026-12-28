package com.jobautomation.dto;

import jakarta.validation.constraints.NotNull;

/** Who you are and what you want. Every field is required in a save, so a half-filled request can't wipe the resume. */
public record Profile(
        @NotNull String name,
        @NotNull String email,
        @NotNull String phone,
        @NotNull String linkedin,
        @NotNull String github,
        @NotNull String city,
        @NotNull String preferences,
        @NotNull String resumeMaster,
        @NotNull String filterLocations,
        @NotNull String filterTitleInclude,
        @NotNull String filterTitleExclude) {
}
