package com.jobautomation.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.jobautomation.entity.Job;
import com.jobautomation.enums.JobStatus;
import com.jobautomation.repository.ApplicationRepository;
import com.jobautomation.repository.JobRepository;
import com.jobautomation.repository.TaskRepository;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** A pretend Google on this computer, with a key made for this test. */
@SpringBootTest(properties = {"app.data-dir=target/sheet-test", "app.worker.enabled=false"})
class SheetServiceTest {

    static final List<List<String>> ROWS = new ArrayList<>();
    static final Map<String, String> written = new LinkedHashMap<>();
    static final JsonMapper JSON = new JsonMapper();
    static String assertion;

    @Autowired SheetService sheet;
    @Autowired SettingsService settings;
    @Autowired JobRepository jobs;
    @Autowired ApplicationRepository applications;
    @Autowired TaskRepository tasks;

    @DynamicPropertySource
    static void google(DynamicPropertyRegistry registry) throws IOException {
        HttpServer site = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        site.createContext("/token", x -> {
            String form = new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            assertion = URLDecoder.decode(form.substring(form.indexOf("assertion=") + 10), StandardCharsets.UTF_8);
            reply(x, "{\"access_token\":\"made-up\"}");
        });
        site.createContext("/sheets", x -> {
            if (x.getRequestMethod().equals("POST")) {
                for (JsonNode d : JSON.readTree(x.getRequestBody().readAllBytes()).path("data")) {
                    String range = d.path("range").asString("");
                    written.put(range.substring(range.indexOf('!') + 1), d.path("values").path(0).path(0).asString(""));
                }
                reply(x, "{}");
            } else {
                reply(x, JSON.writeValueAsString(Map.of("values", ROWS)));
            }
        });
        site.start();
        String base = "http://127.0.0.1:" + site.getAddress().getPort();
        registry.add("app.sheet.url", () -> base + "/sheets");
        registry.add("app.sheet.token-url", () -> base + "/token");
    }

    private static void reply(HttpExchange x, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        x.sendResponseHeaders(200, bytes.length);
        x.getResponseBody().write(bytes);
        x.close();
    }

    private static List<String> row(String title, String link, String status) {
        return List.of(title, "Practice Co", link, status);
    }

    @Test
    void queuesNewRowsOnceAndWritesTheResultToTheRightRow() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();
        String pem = "-----BEGIN PRIVATE KEY-----\n" + Base64.getMimeEncoder().encodeToString(pair.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";
        Files.createDirectories(Path.of("target/sheet-test"));
        Files.writeString(Path.of("target/sheet-test/google-service-account.json"),
                JSON.writeValueAsString(Map.of("client_email", "test@example.com", "private_key", pem)));
        applications.deleteAll();
        tasks.deleteAll();
        jobs.deleteAll();
        settings.set("sheet_id", "https://docs.google.com/spreadsheets/d/made-up-sheet-id-123456/edit");
        ROWS.add(List.of("Job Title", "Company", "Apply Link", "Status"));
        ROWS.add(row("Java Developer", "https://example.com/1", ""));
        ROWS.add(row("Old", "https://example.com/2", "Applied"));
        ROWS.add(row("No link", "n/a", ""));
        ROWS.add(row("Java Developer", "https://example.com/1", ""));

        sheet.sync();

        assertThat(jobs.findAll()).singleElement().extracting(Job::getSheetRow).isEqualTo(2);
        assertThat(tasks.findAll()).extracting(t -> t.getType()).containsExactly("apply_now");
        assertThat(written).containsEntry("E1", "Processed At").containsEntry("D2", "Queued")
                .containsEntry("D5", "Duplicate: already processed").doesNotContainKeys("D3", "D4");
        String[] parts = assertion.split("\\.");
        Signature check = Signature.getInstance("SHA256withRSA");
        check.initVerify(pair.getPublic());
        check.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
        assertThat(check.verify(Base64.getUrlDecoder().decode(parts[2]))).isTrue();

        // The row was moved down by a sort before the result came in.
        ROWS.add(1, row("Newer", "https://example.com/3", "Applied"));
        Job job = jobs.findAll().get(0);
        job.setStatus(JobStatus.APPLIED);
        jobs.save(job);
        written.clear();
        sheet.report(job.getId());
        assertThat(written).containsEntry("D3", "Applied").doesNotContainKey("D2");
    }
}
