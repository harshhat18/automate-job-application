package com.jobautomation.handler.impl;

import com.jobautomation.entity.Task;
import com.jobautomation.handler.TaskHandler;
import com.jobautomation.service.ResumeService;

import org.springframework.stereotype.Component;

@Component
public class TailorResumeHandler implements TaskHandler {

    private final ResumeService resumes;

    TailorResumeHandler(ResumeService resumes) {
        this.resumes = resumes;
    }

    @Override
    public String type() {
        return "tailor_resume";
    }

    @Override
    public void handle(Task task) {
        resumes.tailor(task.getJobId());
    }
}
