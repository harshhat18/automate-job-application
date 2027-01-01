package com.jobautomation.service;

import java.util.List;

import com.jobautomation.dto.JobDetail;
import com.jobautomation.dto.JobView;
import com.jobautomation.enums.JobStatus;

public interface JobService {

    JobDetail detail(Integer jobId);

    /** Newest first, at most 200. */
    List<JobView> latest();

    /** Jobs in one state, best score first, at most 200. */
    List<JobView> withStatus(JobStatus status);

    /** Jobs whose company or title contains the text, newest first, at most 200. Status may be null. */
    List<JobView> search(String text, JobStatus status);
}
