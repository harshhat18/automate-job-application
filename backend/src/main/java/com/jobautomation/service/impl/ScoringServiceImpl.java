package com.jobautomation.service.impl;

import java.util.List;
import java.util.Map;

import com.jobautomation.dto.Fit;
import com.jobautomation.entity.Job;
import com.jobautomation.enums.JobStatus;
import com.jobautomation.repository.JobRepository;
import com.jobautomation.service.AgentService;
import com.jobautomation.service.ResearchRequestService;
import com.jobautomation.service.ScoringService;
import com.jobautomation.service.SettingsService;

import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class ScoringServiceImpl implements ScoringService {

    private static final Logger log = LoggerFactory.getLogger(ScoringServiceImpl.class);

    private static final int BATCH = 10; // jobs per agent call, keeps each prompt small

    private final JobRepository jobs;
    private final AgentService agent;
    private final SettingsService settings;

    private final ResearchRequestService research;

    ScoringServiceImpl(JobRepository jobs, AgentService agent, SettingsService settings,
            ResearchRequestService research) {
        this.research = research;
        this.jobs = jobs;
        this.agent = agent;
        this.settings = settings;
    }

    @Override
    public int scoreNewJobs() {
        List<Job> waiting = jobs.findByScoreIsNullAndStatus(JobStatus.FOUND);
        if (waiting.isEmpty()) {
            return 0;
        }
        if (settings.get("resume_master", "").isBlank()) {
            throw new IllegalStateException("there is no resume to score against: save it in the profile first");
        }
        int threshold = settings.appSettings().scoreThreshold();
        int scored = 0;
        for (int from = 0; from < waiting.size(); from += BATCH) {
            List<Job> batch = waiting.subList(from, Math.min(from + BATCH, waiting.size()));
            Map<Integer, Fit> scores = agent.score(batch);
            for (Job job : batch) {
                Fit fit = scores.get(job.getId());
                if (fit != null) {
                    job.score(fit.score(), threshold, fit.reason());
                    jobs.save(job); // saved batch by batch, so a later failure loses nothing
                    scored++;
                }
            }
        }
        log.info("scored {} of {} jobs", scored, waiting.size());
        research.requestBest(); // here, so scoring after a search queues it too
        return scored;
    }
}
