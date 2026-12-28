package com.jobautomation.dto;

import jakarta.validation.constraints.NotBlank;

public record ApplyNowRequest(@NotBlank String url) {
}
