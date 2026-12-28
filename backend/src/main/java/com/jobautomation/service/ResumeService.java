package com.jobautomation.service;

import com.jobautomation.dto.TailoredView;

/** Your LaTeX resume, the tailored ones, and which PDF each application attaches. */
public interface ResumeService {

    String master();

    /** Saved only if it compiles. */
    void saveMaster(String latex);

    /** Makes the LaTeX master from your saved resume text. Keeps an existing one unless replace is true. */
    String convertMaster(boolean replace);

    byte[] masterPdf();

    /** Runs the Resume agent. What it writes is not attached until you choose it. */
    void tailor(Integer jobId);

    TailoredView tailored(Integer jobId);

    void saveTailored(Integer jobId, String latex);

    byte[] tailoredPdf(Integer jobId);

    void choose(Integer jobId, boolean useTailored);
}
