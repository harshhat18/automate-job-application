package com.jobautomation.service.impl;

import java.util.List;
import java.util.NoSuchElementException;

import com.jobautomation.enums.JobStatus;
import com.jobautomation.enums.TaskStatus;
import com.jobautomation.repository.JobRepository;
import com.jobautomation.repository.ResearchRepository;
import com.jobautomation.repository.TaskRepository;
import com.jobautomation.service.ResearchRequestService;
import com.jobautomation.service.SettingsService;
import com.jobautomation.service.TaskQueueService;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

@Service
public class ResearchRequestServiceImpl implements ResearchRequestService {

    private final JobRepository jobs;
    private final ResearchRepository research;
    private final TaskRepository tasks;
    private final TaskQueueService queue;
    private final SettingsService settings;

    // @Lazy: the queue holds the handlers, and the score handler holds this service.
    ResearchRequestServiceImpl(JobRepository jobs, ResearchRepository research, TaskRepository tasks,
            @Lazy TaskQueueService queue, SettingsService settings) {
        this.jobs = jobs;
        this.research = research;
        this.tasks = tasks;
        this.queue = queue;
        this.settings = settings;
    }

    @Override
    public boolean request(Integer jobId) {
        if (!jobs.existsById(jobId)) {
            throw new NoSuchElementException("job " + jobId + " not found");
        }
        if (tasks.existsByJobIdAndTypeInAndStatusIn(jobId, List.of("research"), List.of(TaskStatus.QUEUED, TaskStatus.RUNNING))) {
            return false;
        }
        queue.enqueue("research", jobId);
        return true;
    }

    @Override
    public void requestBest() {
        int best = Integer.parseInt(settings.get("research_top_n", "5"));
        jobs.findTop200ByStatusOrderByScoreDesc(JobStatus.SHORTLISTED).stream()
                .filter(job -> !research.existsById(job.getId()))
                .limit(best)
                .forEach(job -> request(job.getId()));
    }
}
