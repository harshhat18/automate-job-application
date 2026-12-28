package com.jobautomation.service;

/** Asks for a tailored resume. The work itself is ResumeService.tailor, run by the queue. */
public interface TailorRequestService {

    /** False when this job is already waiting. */
    boolean request(Integer jobId);
}
