package com.jobautomation.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import com.jobautomation.repository.ApiUsageRepository;
import com.jobautomation.repository.JobRepository;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** A pretend freehire on this computer. JobSpy and the company boards are switched off. */
@SpringBootTest(properties = {"app.data-dir=target/search-test", "app.search.jobspy-sites=", "app.search.limit.freehire=2",
        "app.search.registry-dir=target/no-registry", "app.worker.enabled=false"})
class JobSearchServiceTest {

    static HttpServer site;

    @MockitoBean ScoringService scoring; // no real agent calls from a search test

    @Autowired JobSearchService search;
    @Autowired SettingsService settings;
    @Autowired JobRepository jobs;
    @Autowired ApiUsageRepository usage;

    @DynamicPropertySource
    static void freehire(DynamicPropertyRegistry registry) throws IOException {
        start();
        registry.add("app.search.freehire-url", () -> address() + "/search");
    }

    @BeforeAll
    static synchronized void start() throws IOException {
        if (site != null) {
            return;
        }
        site = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        site.createContext("/search", x -> {
            String body = """
                    {"data":[
                     {"title":"Java Developer","company":"Practice Co","location":"Bangalore","url":"","public_slug":"a","apply_url":"%s/go"},
                     {"title":"Java Developer","company":"Other Co","location":"Chennai","url":"https://example.com/2"},
                     {"title":"Senior Java Developer","company":"Practice Co","location":"Bengaluru","url":"https://example.com/3"},
                     {"title":"Compliance Analyst","company":"Practice Co","location":"Bengaluru","url":"https://example.com/4"},
                     {"title":"Bad Link","company":"Other Co","location":"Bengaluru","url":"javascript:alert(1)"}]}""".formatted(address());
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            x.sendResponseHeaders(200, bytes.length);
            x.getResponseBody().write(bytes);
            x.close();
        });
        site.createContext("/go", x -> {
            x.getResponseHeaders().add("Location", "https://example.com/real-posting");
            x.sendResponseHeaders(302, -1);
            x.close();
        });
        site.start();
    }

    static String address() {
        return "http://127.0.0.1:" + site.getAddress().getPort();
    }

    @AfterAll
    static void stop() {
        site.stop(0);
    }

    @Test
    void savesMatchingJobsOnceWithTheRealLinkAndStopsAtTheDailyLimit() {
        jobs.deleteAll();
        usage.deleteAll();
        settings.set("search_queries", "java developer in bengaluru");
        settings.set("filter_locations", "bengaluru");
        settings.set("filter_title_include", "java, link"); // filters you set yourself still apply
        settings.set("filter_title_exclude", "senior");

        search.search();
        assertThat(jobs.findAll()).singleElement().satisfies(j -> assertThat(j.getUrl()).isEqualTo("https://example.com/real-posting"));
        assertThat(search.lastReport().orElseThrow().added()).containsEntry("freehire", 1);

        search.search(); // same job again
        assertThat(jobs.count()).isEqualTo(1);
        search.search(); // third call of the day
        assertThat(search.lastReport().orElseThrow().problems()).anyMatch(p -> p.contains("limit is used up"));
    }
}
