package com.jobautomation.source.impl;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import com.jobautomation.dto.FoundJob;
import com.jobautomation.dto.Query;
import com.jobautomation.dto.SearchCriteria;
import com.jobautomation.service.QuotaService;
import com.jobautomation.source.JobSource;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs the JobSpy program. It reads search results without any login. No proxies: a site that refuses us is
 * left alone for the rest of that search. Job pages are not opened, so these jobs have no description.
 */
@Component
@Order(3)
public class JobSpySource implements JobSource {

    private final QuotaService quota;
    private final JsonMapper json;
    private final Path command;
    private final List<String> sites;
    private final int limit;

    JobSpySource(QuotaService quota, JsonMapper json, @Value("${app.search.jobspy}") String command,
            @Value("${app.search.jobspy-sites}") List<String> sites, @Value("${app.search.limit.jobspy}") int limit) {
        this.quota = quota;
        this.json = json;
        this.command = Path.of(command).toAbsolutePath().normalize();
        this.sites = sites;
        this.limit = limit;
    }

    @Override
    public String name() {
        return "jobspy";
    }

    @Override
    public List<FoundJob> search(SearchCriteria criteria) {
        List<FoundJob> found = new ArrayList<>();
        if (!sites.isEmpty() && !Files.isRegularFile(command)) {
            criteria.problems().add("jobspy: not installed at " + command);
            return found;
        }
        for (String site : sites) {
            for (Query query : criteria.queries()) {
                if (!quota.tryUse("jobspy-" + site, limit)) {
                    criteria.problems().add(site + ": today's limit is used up");
                    break;
                }
                try {
                    for (String line : run(site, query)) {
                        FoundJob job = parse(site, json.readTree(line));
                        if (criteria.filter().passes(job.title(), job.location())) {
                            found.add(job);
                        }
                    }
                } catch (IOException | RuntimeException e) {
                    criteria.problems().add(site + ": " + e.getMessage());
                    break; // blocked or broken: don't keep asking
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return found;
                }
            }
        }
        return found;
    }

    private List<String> run(String site, Query query) throws IOException, InterruptedException {
        Path out = Files.createTempFile("jobspy", ".out");
        Path err = Files.createTempFile("jobspy", ".err");
        try {
            ProcessBuilder builder = new ProcessBuilder(command.toString(), query.term(), "--site", site,
                    "--location", query.location(), "--country-indeed", "India", "--hours-old", "168", "-n", "20")
                    .redirectOutput(out.toFile())
                    .redirectError(err.toFile());
            builder.environment().put("PYTHONIOENCODING", "utf-8");
            Process process = builder.start();
            if (!process.waitFor(3, TimeUnit.MINUTES)) {
                process.destroyForcibly();
                throw new IOException("timed out");
            }
            if (process.exitValue() != 0) {
                String error = new String(Files.readAllBytes(err), StandardCharsets.UTF_8).strip();
                throw new IOException(error.substring(0, Math.min(error.length(), 200)));
            }
            return Files.readAllLines(out).stream().filter(l -> l.startsWith("{")).toList();
        } finally {
            Files.deleteIfExists(out);
            Files.deleteIfExists(err);
        }
    }

    static FoundJob parse(String site, JsonNode j) {
        return new FoundJob(j.path("title").asString(""), j.path("company").asString(""), j.path("location").asString(""),
                j.path("job_url_direct").asString(j.path("job_url").asString("")), j.path("description").asString(""), site);
    }
}
