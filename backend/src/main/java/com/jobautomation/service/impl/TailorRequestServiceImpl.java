package com.jobautomation.service.impl;

import java.util.List;
import java.util.NoSuchElementException;

import com.jobautomation.entity.Job;
import com.jobautomation.enums.TaskStatus;
import com.jobautomation.repository.JobRepository;
import com.jobautomation.repository.TaskRepository;
import com.jobautomation.service.ResumeService;
import com.jobautomation.service.TailorRequestService;
import com.jobautomation.service.TaskQueueService;

import org.springframework.stereotype.Service;

@Service
public class TailorRequestServiceImpl implements TailorRequestService {

    private final JobRepository jobs;
    private final TaskRepository tasks;
    private final TaskQueueService queue;
    private final ResumeService resumes;

    TailorRequestServiceImpl(JobRepository jobs, TaskRepository tasks, TaskQueueService queue, ResumeService resumes) {
        this.jobs = jobs;
        this.tasks = tasks;
        this.queue = queue;
        this.resumes = resumes;
    }

    @Override
    public boolean request(Integer jobId) {
        Job job = jobs.findById(jobId).orElseThrow(() -> new NoSuchElementException("job " + jobId + " not found"));
        if (resumes.master().isBlank()) {
            throw new IllegalArgumentException("there is no LaTeX resume yet: convert or save one first");
        }
        if (job.getDescription() == null || job.getDescription().isBlank()) {
            throw new IllegalArgumentException("this job has no description to tailor the resume to");
        }
        if (tasks.existsByJobIdAndTypeInAndStatusIn(jobId, List.of("tailor_resume"), List.of(TaskStatus.QUEUED, TaskStatus.RUNNING))) {
            return false;
        }
        queue.enqueue("tailor_resume", jobId);
        return true;
    }
}
