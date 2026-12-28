package com.jobautomation.source.impl;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;

import com.jobautomation.dto.FoundJob;
import com.jobautomation.dto.SearchCriteria;
import com.jobautomation.entity.Company;
import com.jobautomation.repository.CompanyRepository;
import com.jobautomation.service.SettingsService;
import com.jobautomation.source.JobSource;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Public Greenhouse, Lever and Ashby boards. Your companies are checked every time. The career-ops list is
 * far too long for that, so each search checks the next slice and keeps the companies that have a match.
 */
@Component
@Order(1) // first: these links lead straight to a form the app can fill
public class BoardSource implements JobSource {

    private static final String CURSOR = "registry_cursor";

    private final CompanyRepository companies;
    private final SettingsService settings;
    private final JsonMapper json;
    private final Path registry;
    private final int perRun;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    BoardSource(CompanyRepository companies, SettingsService settings, JsonMapper json,
            @Value("${app.search.registry-dir}") String registry, @Value("${app.search.boards-per-run}") int perRun) {
        this.companies = companies;
        this.settings = settings;
        this.json = json;
        this.registry = Path.of(registry);
        this.perRun = perRun;
    }

    @Override
    public String name() {
        return "company boards";
    }

    @Override
    public List<FoundJob> search(SearchCriteria criteria) {
        List<Company> mine = companies.findAll().stream().filter(Company::isActive).toList();
        List<Company> next = nextSlice(criteria.problems());
        List<Company> all = new ArrayList<>(mine);
        all.addAll(next);
        List<FoundJob> found = new ArrayList<>();
        int failed = 0;
        Semaphore atOnce = new Semaphore(8); // gentle on the boards
        try (var threads = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<List<FoundJob>>> results = all.stream().map(c -> threads.submit(() -> {
                atOnce.acquire();
                try {
                    return fetch(c).stream().filter(j -> criteria.filter().passes(j.title(), j.location())).toList();
                } finally {
                    atOnce.release();
                }
            })).toList();
            for (int i = 0; i < all.size(); i++) {
                Company company = all.get(i);
                try {
                    List<FoundJob> jobs = results.get(i).get();
                    found.addAll(jobs);
                    if (!jobs.isEmpty() && !companies.existsByAtsAndSlug(company.getAts(), company.getSlug())) {
                        companies.save(company);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("search interrupted", e);
                } catch (Exception e) {
                    failed++; // many listed boards are closed by now
                }
            }
        }
        if (failed > 0) {
            criteria.problems().add("company boards: " + failed + " of " + all.size() + " did not answer");
        }
        return found;
    }

    private List<Company> nextSlice(List<String> problems) {
        List<String> rows = new ArrayList<>();
        for (String ats : List.of("greenhouse", "lever", "ashby")) {
            Path file = registry.resolve(ats + ".ndjson");
            if (!Files.isRegularFile(file)) {
                continue;
            }
            try {
                rows.addAll(Files.readAllLines(file));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        if (rows.isEmpty()) {
            problems.add("company boards: no company list in " + registry);
            return List.of();
        }
        int from = Math.floorMod(Integer.parseInt(settings.get(CURSOR, "0")), rows.size());
        List<Company> slice = new ArrayList<>();
        for (int i = 0; i < Math.min(perRun, rows.size()); i++) {
            JsonNode row = json.readTree(rows.get((from + i) % rows.size()));
            String ats = row.path("ats").asString("") + ("lever".equals(row.path("ats").asString("")) && "eu".equals(row.path("region").asString("")) ? "-eu" : "");
            String slug = row.path("board").asString("");
            if (slug.matches("[\\w.-]+") && !companies.existsByAtsAndSlug(ats, slug)) {
                slice.add(new Company(ats, slug, row.path("name").asString(slug)));
            }
        }
        settings.set(CURSOR, String.valueOf((from + perRun) % rows.size()));
        return slice;
    }

    /** All open jobs on one company's board. */
    public List<FoundJob> fetch(Company c) throws IOException, InterruptedException {
        String url = switch (c.getAts()) {
            case "greenhouse" -> "https://boards-api.greenhouse.io/v1/boards/" + c.getSlug() + "/jobs?content=true";
            case "lever" -> "https://api.lever.co/v0/postings/" + c.getSlug() + "?mode=json";
            case "lever-eu" -> "https://api.eu.lever.co/v0/postings/" + c.getSlug() + "?mode=json";
            case "ashby" -> "https://api.ashbyhq.com/posting-api/job-board/" + c.getSlug();
            default -> throw new IllegalArgumentException("unknown board type " + c.getAts());
        };
        HttpResponse<String> response = http.send(
                HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20)).build(), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IOException("HTTP " + response.statusCode());
        }
        return parse(c.getAts(), c.getName(), json.readTree(response.body()));
    }

    static List<FoundJob> parse(String ats, String company, JsonNode data) {
        if (ats.startsWith("lever")) {
            return data.valueStream().map(j -> new FoundJob(j.path("text").asString(""), company,
                    j.path("categories").path("location").asString(""), j.path("applyUrl").asString(j.path("hostedUrl").asString("")),
                    j.path("descriptionPlain").asString(""), "lever")).toList();
        }
        boolean ashby = "ashby".equals(ats);
        return data.path("jobs").valueStream().map(j -> new FoundJob(j.path("title").asString(""), company,
                ashby ? j.path("location").asString("") : j.path("location").path("name").asString(""),
                ashby ? j.path("applyUrl").asString(j.path("jobUrl").asString("")) : j.path("absolute_url").asString(""),
                ashby ? j.path("descriptionPlain").asString("") : text(j.path("content").asString("")),
                ats)).toList();
    }

    // Greenhouse sends its HTML escaped.
    private static String text(String html) {
        return HtmlUtils.htmlUnescape(HtmlUtils.htmlUnescape(html).replaceAll("<[^>]*>", " ")).replaceAll("\\s+", " ").strip();
    }
}
