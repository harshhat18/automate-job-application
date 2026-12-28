package com.jobautomation.dto;

import java.util.List;

import com.jobautomation.entity.Task;
import com.jobautomation.enums.JobStatus;

/** One job with everything its page shows. The tasks tell what is running and what failed. */
public record JobDetail(Integer id, String source, String company, String title, String location, String url,
        String applyUrl, String description, JobStatus status, Integer score, String reason, List<Task> tasks) {
}
