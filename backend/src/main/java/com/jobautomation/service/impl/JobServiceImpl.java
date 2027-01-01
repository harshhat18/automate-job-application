package com.jobautomation.service.impl;

import java.util.List;
import java.util.NoSuchElementException;

import com.jobautomation.dto.JobDetail;
import com.jobautomation.dto.JobView;
import com.jobautomation.entity.Job;
import com.jobautomation.enums.JobStatus;
import com.jobautomation.repository.JobRepository;
import com.jobautomation.repository.TaskRepository;
import com.jobautomation.service.JobService;

import org.springframework.stereotype.Service;

@Service
public class JobServiceImpl implements JobService {

    private final JobRepository jobs;

    private final TaskRepository tasks;

    JobServiceImpl(JobRepository jobs, TaskRepository tasks) {
        this.jobs = jobs;
        this.tasks = tasks;
    }

    @Override
    public JobDetail detail(Integer jobId) {
        Job j = jobs.findById(jobId).orElseThrow(() -> new NoSuchElementException("job " + jobId + " not found"));
        return new JobDetail(j.getId(), j.getSource(), j.getCompany(), j.getTitle(), j.getLocation(), j.getUrl(),
                j.getApplyUrl(), j.getDescription(), j.getStatus(), j.getScore(), j.getFitReason(),
                tasks.findTop20ByJobIdOrderByIdDesc(jobId));
    }

    @Override
    public List<JobView> latest() {
        return views(jobs.findTop200ByOrderByIdDesc());
    }

    @Override
    public List<JobView> withStatus(JobStatus status) {
        return views(jobs.findTop200ByStatusOrderByScoreDesc(status));
    }

    @Override
    public List<JobView> search(String text, JobStatus status) {
        return views(jobs.search(text, status));
    }

    private static List<JobView> views(List<Job> list) {
        return list.stream().map(j -> new JobView(j.getId(), j.getSource(), j.getCompany(),
                j.getTitle(), j.getLocation(), j.getUrl(), j.getStatus(), j.getScore(), j.getFitReason())).toList();
    }
}
