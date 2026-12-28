package com.jobautomation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import com.jobautomation.dto.AppSettings;
import com.jobautomation.dto.ApplicationView;
import com.jobautomation.dto.Profile;
import com.jobautomation.entity.Job;
import com.jobautomation.enums.JobStatus;
import com.jobautomation.repository.AnswerRepository;
import com.jobautomation.repository.ApplicationRepository;
import com.jobautomation.repository.JobRepository;
import com.jobautomation.repository.TaskRepository;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** Applying from start to finish, on a practice job site that runs on this computer. The AI is faked. */
@SpringBootTest(properties = "app.data-dir=target/apply-test")
class ApplyFlowTest {

    static HttpServer site;
    static final AtomicInteger sent = new AtomicInteger();
    static final String UNKNOWN = "[{\"id\":\"s0_3\",\"answer\":\"UNKNOWN\",\"source\":\"unknown\"}]";
    static final String KNOWN = "[{\"id\":\"s0_3\",\"answer\":\"30 days\",\"source\":\"answer_bank\"}]";

    @Autowired ApplicationService applications;
    @Autowired TaskQueueService queue;
    @Autowired ProfileService profiles;
    @Autowired AnswerService answers;
    @Autowired ApplicationRepository applicationRows;
    @Autowired JobRepository jobs;
    @Autowired TaskRepository tasks;
    @Autowired AnswerRepository answerRows;
    @Autowired SettingsService settings;
    @MockitoBean ClaudeService claude;

    @BeforeAll
    static void startSite() throws IOException {
        site = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        page("/job", "<title>Java Developer at Practice Co</title><h1>Java Developer</h1><a href='/form'>Apply</a>");
        page("/form", "<p>Thank you for your interest in Practice Co.</p><form method='post' action='/sent' enctype='multipart/form-data'>"
                + "<label>First name <input name='first' required></label><label>Email <input name='email' type='email' required></label>"
                + "<label>Resume <input type='file' name='resume'></label><label>Notice period * <input name='notice' required></label>"
                + "<button type='submit'>Submit application</button></form>");
        site.createContext("/sent", exchange -> {
            exchange.getRequestBody().readAllBytes();
            sent.incrementAndGet();
            reply(exchange, "<h1>Thank you for applying to Practice Co.</h1>");
        });
        site.start();
        Files.createDirectories(Path.of("target/apply-test/resume"));
        Files.writeString(Path.of("target/apply-test/resume/resume.pdf"), "made-up resume");
    }

    private static void page(String path, String html) {
        site.createContext(path, exchange -> reply(exchange, html));
    }

    private static void reply(com.sun.net.httpserver.HttpExchange exchange, String html) throws IOException {
        byte[] body = html.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
        exchange.sendResponseHeaders(200, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    @AfterAll
    static void stopSite() {
        site.stop(0);
    }

    @BeforeEach
    void empty() {
        tasks.deleteAll();
        applicationRows.deleteAll();
        jobs.deleteAll();
        answerRows.deleteAll();
        sent.set(0);
        settings.save(new AppSettings("review", 60, 30, true, "", ""));
        profiles.save(new Profile("Asha Test", "asha@example.com", "", "", "", "", "", "Java developer", "", "", ""));
        when(claude.ask(anyString(), anyString())).thenReturn(KNOWN);
    }

    private String link() {
        return "http://127.0.0.1:" + site.getAddress().getPort() + "/job";
    }

    private void work() {
        while (queue.processOne()) {
            // run everything that is waiting
        }
    }

    private ApplicationView view(Integer jobId) {
        return applications.find(jobId).orElseThrow();
    }

    @Test
    void isSentOnlyAfterSubmitAndOnlyOnce() {
        Integer job = applications.applyNow(link()).jobId();
        assertThat(applications.applyNow(link()).state()).isEqualTo("running"); // pasted twice: one task
        work();

        assertThat(view(job).status()).isEqualTo(JobStatus.AWAITING_REVIEW);
        assertThat(view(job).title()).isEqualTo("Java Developer at Practice Co");
        assertThat(applications.screenshot(job)).isPresent();
        assertThat(sent).hasValue(0);

        assertThat(applications.submit(job, Map.of("s0_3", "45 days"))).isTrue();
        assertThat(applications.submit(job, Map.of())).isFalse(); // already approved
        work();

        assertThat(view(job).status()).isEqualTo(JobStatus.APPLIED);
        assertThat(view(job).error()).contains("confirmation seen: \"Thank you for applying");
        assertThat(view(job).submittedAt()).isNotNull();
        assertThat(view(job).answers()).anySatisfy(a -> assertThat(a.answer()).isEqualTo("45 days"));
        assertThat(sent).hasValue(1);
        assertThat(applications.applyNow(job).state()).isEqualTo("applied");
        assertThat(applications.cancel(job)).isFalse();
    }

    @Test
    void anUnknownAnswerIsAskedOnceThenRemembered() {
        when(claude.ask(anyString(), anyString())).thenReturn(UNKNOWN);
        Integer job = applications.applyNow(link()).jobId();
        work();
        assertThat(view(job).status()).isEqualTo(JobStatus.NEEDS_INPUT);
        assertThat(view(job).error()).contains("Notice period");

        assertThat(applications.answer(job, Map.of())).isFalse();
        assertThat(applications.answer(job, Map.of("s0_3", "60 days"))).isTrue();
        work(); // the fake agent still says UNKNOWN: the saved answer wins

        assertThat(view(job).status()).isEqualTo(JobStatus.AWAITING_REVIEW);
        assertThat(view(job).answers()).anySatisfy(a -> assertThat(a.answer()).isEqualTo("60 days"));
        assertThat(answers.all()).hasSize(1);
        assertThat(sent).hasValue(0);
    }

    @Test
    void aSendThatWasCutOffIsNeverRepeated() {
        Integer job = applications.applyNow(link()).jobId();
        work();
        applications.submit(job, Map.of());
        var row = applicationRows.findByJobId(job).orElseThrow();
        row.setStatus(JobStatus.SUBMITTING); // as if the app stopped in the middle of sending
        applicationRows.save(row);
        work();

        assertThat(view(job).status()).isEqualTo(JobStatus.FAILED);
        assertThat(view(job).error()).contains("check your email");
        assertThat(sent).hasValue(0);
    }

    @Test
    void cancelStopsAReviewedForm() {
        Integer job = applications.applyNow(link()).jobId();
        work();
        assertThat(applications.cancel(job)).isTrue();
        assertThat(applications.submit(job, Map.of())).isFalse();
        work();
        assertThat(view(job).status()).isEqualTo(JobStatus.REJECTED);
        assertThat(sent).hasValue(0);
    }

    @Test
    void pastTheDailyLimitAnAutomaticApplicationWaitsForYou() {
        settings.save(new AppSettings("auto", 60, 0, false, "", ""));
        Integer job = applications.applyNow(link()).jobId();
        work();
        assertThat(view(job).status()).isEqualTo(JobStatus.AWAITING_REVIEW);
        assertThat(sent).hasValue(0);
    }

    @Test
    void aBlockedSiteIsNeverOpened() {
        Integer job = applications.applyNow("https://www.linkedin.com/jobs/view/1").jobId();
        work();
        assertThat(view(job).status()).isEqualTo(JobStatus.MANUAL_APPLY);
    }

    @Test
    void theSamePostingIsNotAppliedToTwiceUnderAnotherRow() {
        Job first = Job.pasted(link(), "practice");
        first.setStatus(JobStatus.APPLIED);
        jobs.save(first);
        Job twin = Job.pasted(link(), "practice");
        twin.describe("Same job, another row", "");
        org.springframework.test.util.ReflectionTestUtils.setField(twin, "dedupeKey", "other");
        twin = jobs.save(twin);
        assertThat(applications.applyNow(twin.getId()).state()).isEqualTo("applied");
    }
}
