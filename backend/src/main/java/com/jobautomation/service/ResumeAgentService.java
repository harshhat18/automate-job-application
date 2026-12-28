package com.jobautomation.service;

import com.jobautomation.dto.ResumeDraft;
import com.jobautomation.entity.Job;

/** The Resume agent, with its replies checked before anything is kept. */
public interface ResumeAgentService {

    /** Turns the plain text of your resume into a LaTeX document. */
    String convert(String resumeText);

    /** Rewrites the body of your LaTeX resume for one job. The layout (preamble) stays yours. */
    ResumeDraft tailor(Job job, String masterLatex);
}
