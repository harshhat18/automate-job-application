package com.jobautomation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.jobautomation.dto.FoundJob;
import com.jobautomation.entity.Job;
import com.jobautomation.enums.JobStatus;
import com.jobautomation.repository.JobRepository;
import com.jobautomation.repository.TaskRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(properties = {"app.data-dir=target/scoring-test", "app.worker.enabled=false"})
class ScoringServiceTest {

    @Autowired ScoringService scoring;
    @Autowired JobRepository jobs;
    @Autowired TaskRepository tasks;
    @Autowired SettingsService settings;
    @MockitoBean ClaudeService claude;

    private Job job(String title) {
        return jobs.save(Job.found(new FoundJob(title, "Practice Co", "Bengaluru", "https://example.com/" + title, "", "test")));
    }

    @Test
    void shortlistsGoodScoresAndRejectsAScoreForAJobNeverSent() {
        jobs.deleteAll();
        tasks.deleteAll();
        settings.set("resume_master", "Java developer");
        Integer good = job("Java").getId();
        Integer poor = job("Sales").getId();
        when(claude.ask(eq("scout"), anyString()))
                .thenReturn("[{\"id\":999999,\"score\":90}]") // made up: asked again
                .thenReturn("[{\"id\":" + good + ",\"score\":85,\"reason\":\"Same work\"},{\"id\":" + poor + ",\"score\":10}]");

        assertThat(scoring.scoreNewJobs()).isEqualTo(2);
        assertThat(jobs.findById(good).orElseThrow().getStatus()).isEqualTo(JobStatus.SHORTLISTED);
        assertThat(jobs.findById(good).orElseThrow().getFitReason()).isEqualTo("Same work");
        assertThat(jobs.findById(poor).orElseThrow().getStatus()).isEqualTo(JobStatus.FOUND);
        assertThat(tasks.findAll()).extracting(t -> t.getJobId()).containsExactly(good); // research is queued
        assertThat(scoring.scoreNewJobs()).isZero(); // nothing is scored twice
    }
}
