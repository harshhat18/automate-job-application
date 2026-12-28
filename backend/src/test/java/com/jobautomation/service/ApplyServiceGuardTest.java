package com.jobautomation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;

import com.jobautomation.browser.BrowserSession;
import com.jobautomation.entity.Application;
import com.jobautomation.entity.Job;
import com.jobautomation.enums.JobStatus;
import com.jobautomation.repository.ApplicationRepository;
import com.jobautomation.repository.JobRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(properties = "app.data-dir=target/guard-test")
class ApplyServiceGuardTest {

    @Autowired ApplyService apply;
    @Autowired ApplicationRepository applications;
    @Autowired JobRepository jobs;
    @MockitoBean BrowserService browser;
    @MockitoBean CompanySiteService companySites;

    @Test
    void anErrorAfterSubmitNeverOpensAWindow() throws Exception {
        Files.createDirectories(Path.of("target/guard-test/resume"));
        Files.writeString(Path.of("target/guard-test/resume/resume.pdf"), "made-up resume");
        applications.deleteAll();
        jobs.deleteAll();
        Job job = jobs.save(Job.pasted("https://example.com/job", "example"));
        Application row = new Application(job.getId());
        row.setMode("review");
        row.setStatus(JobStatus.APPROVED);
        applications.save(row);
        when(browser.open(false)).thenReturn(mock(BrowserSession.class));
        when(companySites.fillHidden(any(), any(), any(), any(), any())).thenAnswer(call -> {
            call.<Runnable>getArgument(4).run(); // Submit is about to be pressed
            throw new IllegalStateException("browser crashed");
        });

        apply.run(job.getId(), true);

        Application after = applications.findByJobId(job.getId()).orElseThrow();
        assertThat(after.getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(after.getError()).contains("browser crashed", "check your email");
        verify(browser, never()).openSignedIn();
    }
}
