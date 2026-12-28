package com.jobautomation.service;

import com.jobautomation.dto.ResearchView;

public interface ResearchService {

    /** Researches the company, then queues drafts if someone to write to was found. */
    void research(Integer jobId);

    /** Drafts a message for each contact that has none yet. */
    void draft(Integer jobId);

    ResearchView view(Integer jobId);
}
