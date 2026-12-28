package com.jobautomation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import com.jobautomation.dto.FoundJob;
import com.jobautomation.dto.ResearchView;
import com.jobautomation.entity.Job;
import com.jobautomation.enums.JobStatus;
import com.jobautomation.repository.ApiUsageRepository;
import com.jobautomation.repository.JobRepository;
import com.jobautomation.repository.OutreachRepository;
import com.jobautomation.repository.ResearchRepository;
import com.jobautomation.repository.TaskRepository;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** A pretend Hunter on this computer and made-up people. No real agent is called. */
@SpringBootTest(properties = {"app.data-dir=target/research-test", "app.worker.enabled=false", "app.hunter.key=test"})
class ResearchServiceTest {

    static final AtomicInteger lookups = new AtomicInteger();

    @Autowired ResearchService research;
    @Autowired ResearchRequestService requests;
    @Autowired JobRepository jobs;
    @Autowired ResearchRepository notes;
    @Autowired OutreachRepository drafts;
    @Autowired TaskRepository tasks;
    @Autowired ApiUsageRepository usage;
    @Autowired SettingsService settings;
    @MockitoBean ClaudeService claude;

    @DynamicPropertySource
    static void hunter(DynamicPropertyRegistry registry) throws IOException {
        HttpServer site = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        site.createContext("/search", x -> {
            lookups.incrementAndGet();
            byte[] body = """
                    {"data":{"emails":[
                     {"type":"generic","value":"info@example.com"},
                     {"type":"personal","first_name":"Test","last_name":"Person","position":"Engineer","value":"test@example.com"}]}}"""
                    .getBytes(StandardCharsets.UTF_8);
            x.sendResponseHeaders(200, body.length);
            x.getResponseBody().write(body);
            x.close();
        });
        site.start();
        registry.add("app.hunter.url", () -> "http://127.0.0.1:" + site.getAddress().getPort() + "/search");
    }

    private Job shortlisted(String title, int score) {
        Job job = Job.found(new FoundJob(title, "Practice Co", "Bengaluru", "https://example.com/" + title, "", "test"));
        job.score(score, 60, "");
        return jobs.save(job);
    }

    @Test
    void researchesTheBestJobsAndDraftsMessagesOnce() {
        drafts.deleteAll();
        notes.deleteAll();
        tasks.deleteAll();
        jobs.deleteAll();
        usage.deleteAll();
        settings.set("research_top_n", "1");
        Integer best = shortlisted("Java", 90).getId();
        Integer next = shortlisted("Backend", 70).getId();
        when(claude.ask(eq("research"), anyString()))
                .thenReturn("{\"summary\":\"Makes practice things.\",\"domain\":\"Example.com\"}");
        when(claude.ask(eq("outreach"), anyString()))
                .thenReturn(draft("See https://made-up.example")) // a link: asked again
                .thenReturn(draft("Could you refer me?"));

        requests.requestBest();
        requests.requestBest();
        assertThat(tasks.findAll()).extracting(t -> t.getJobId()).containsExactly(best);

        research.research(best);
        research.research(next); // same company: the people are reused
        assertThat(lookups.get()).isEqualTo(1);
        assertThat(jobs.findById(best).orElseThrow().getStatus()).isEqualTo(JobStatus.RESEARCHED);

        research.draft(best);
        research.draft(best); // nobody gets a second draft
        ResearchView view = research.view(best);
        assertThat(view.contacts()).extracting(c -> c.email()).containsExactly("test@example.com");
        assertThat(view.drafts()).singleElement().extracting(d -> d.emailDraft().body()).isEqualTo("Could you refer me?");
    }

    private static String draft(String body) {
        return "{\"email\":{\"subject\":\"Java role\",\"body\":\"" + body
                + "\"},\"linkedin\":{\"note\":\"Hello\",\"followup\":\"Thanks\"}}";
    }
}
