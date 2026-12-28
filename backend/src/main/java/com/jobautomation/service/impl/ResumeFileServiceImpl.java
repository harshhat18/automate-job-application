package com.jobautomation.service.impl;

import java.nio.file.Path;

import com.jobautomation.entity.TailoredResume;
import com.jobautomation.repository.TailoredResumeRepository;
import com.jobautomation.service.ResumeFileService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ResumeFileServiceImpl implements ResumeFileService {

    private final TailoredResumeRepository tailored;
    private final Path dataDir;

    ResumeFileServiceImpl(TailoredResumeRepository tailored, @Value("${app.data-dir}") String dataDir) {
        this.tailored = tailored;
        this.dataDir = Path.of(dataDir);
    }

    @Override
    public Path tailoredPdf(Integer jobId) {
        return dataDir.resolve("jobs/" + jobId + "/resume.pdf");
    }

    @Override
    public Path forApplication(Integer jobId) {
        boolean chosen = tailored.findById(jobId).map(TailoredResume::isUseForApply).orElse(false);
        return chosen ? tailoredPdf(jobId) : dataDir.resolve("resume/resume.pdf");
    }
}
