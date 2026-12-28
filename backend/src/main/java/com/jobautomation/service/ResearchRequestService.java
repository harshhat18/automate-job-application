package com.jobautomation.service;

public interface ResearchRequestService {

    /** Queues research for one job. False if it is already queued or running. */
    boolean request(Integer jobId);

    /** Queues research for the best shortlisted jobs that have none yet. */
    void requestBest();
}
