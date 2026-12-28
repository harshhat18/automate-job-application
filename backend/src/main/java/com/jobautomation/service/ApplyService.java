package com.jobautomation.service;

/** Does the actual applying, on the queue thread. */
public interface ApplyService {

    /**
     * @param approved true when you pressed Submit on the reviewed form
     */
    void run(Integer jobId, boolean approved);
}
