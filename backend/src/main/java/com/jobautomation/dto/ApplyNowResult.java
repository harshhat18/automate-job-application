package com.jobautomation.dto;

/** State is queued, running (already waiting) or applied (already done). */
public record ApplyNowResult(Integer jobId, String state) {
}
