package com.jobautomation.dto;

import java.util.List;

import com.jobautomation.enums.JobStatus;

/** An application as the API shows it. */
public record ApplicationView(Integer jobId, String company, String title, String applyUrl, JobStatus status, String error,
        String submittedAt, boolean hasScreenshot, List<Question> questions, List<FieldAnswer> answers) {
}
