package com.jobautomation.dto;

/** A job as a source reports it, before it is saved. */
public record FoundJob(String title, String company, String location, String url, String description, String source) {
}
