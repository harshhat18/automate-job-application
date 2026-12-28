package com.jobautomation.dto;

import com.jobautomation.enums.JobStatus;

public record JobView(Integer id, String source, String company, String title, String location, String url, JobStatus status, Integer score, String reason) {
}
