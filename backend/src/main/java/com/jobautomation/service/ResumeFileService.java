package com.jobautomation.service;

import java.nio.file.Path;

/** Where the resume PDFs are. Kept apart from ResumeService, which needs the queue (and the queue needs applying). */
public interface ResumeFileService {

    /** The PDF of the tailored resume for this job. */
    Path tailoredPdf(Integer jobId);

    /** The PDF an application for this job attaches: your original, unless you chose the tailored one. */
    Path forApplication(Integer jobId);
}
