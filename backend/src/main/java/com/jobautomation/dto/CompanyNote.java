package com.jobautomation.dto;

/** What the Research agent found. The domain is empty when it was not sure. */
public record CompanyNote(String summary, String domain) {
}
