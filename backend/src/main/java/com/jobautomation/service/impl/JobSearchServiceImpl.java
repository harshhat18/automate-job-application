package com.jobautomation.service.impl;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.jobautomation.dto.FoundJob;
import com.jobautomation.dto.JobFilter;
import com.jobautomation.dto.Query;
import com.jobautomation.dto.SearchCriteria;
import com.jobautomation.dto.SearchReport;
import com.jobautomation.entity.Job;
import com.jobautomation.repository.JobRepository;
import com.jobautomation.service.ClaudeService;
import com.jobautomation.service.JobSearchService;
import com.jobautomation.service.ScoringService;
import com.jobautomation.service.SettingsService;
import com.jobautomation.source.JobSource;

import org.springframework.stereotype.Service;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class JobSearchServiceImpl implements JobSearchService {

    private static final Logger log = LoggerFactory.getLogger(JobSearchServiceImpl.class);

    private static final String REPORT = "last_search";

    private final List<JobSource> sources;
    private final JobRepository jobs;
    private final SettingsService settings;
    private final ClaudeService claude;
    private final ScoringService scoring;
    private final JsonMapper json;

    JobSearchServiceImpl(List<JobSource> sources, JobRepository jobs, SettingsService settings, ClaudeService claude, JsonMapper json,
            ScoringService scoring) {
        this.sources = sources;
        this.jobs = jobs;
        this.settings = settings;
        this.claude = claude;
        this.scoring = scoring;
        this.json = json;
    }

    @Override
    public void search() {
        JobFilter filter = JobFilter.of(settings.get("filter_locations", ""), settings.get("filter_title_include", ""),
                settings.get("filter_title_exclude", ""));
        String where = filter.locations().isEmpty() ? "India" : filter.locations().getFirst();
        List<String> problems = new ArrayList<>();
        SearchCriteria criteria = new SearchCriteria(
                queries().stream().limit(5).map(q -> Query.of(q, where)).toList(), filter, problems);
        Map<String, Integer> added = new LinkedHashMap<>();
        for (JobSource source : sources) { // direct company links first, so they win over copies elsewhere
            int count = 0;
            try {
                for (FoundJob job : source.search(criteria)) {
                    count += save(job) ? 1 : 0;
                }
            } catch (RuntimeException e) {
                problems.add(source.name() + ": " + e.getMessage());
            }
            added.put(source.name(), count);
            log.info("search: {} new jobs from {}", count, source.name());
        }
        // Inside the search, not a task of its own: a failure here must not make the search run again.
        try {
            scoring.scoreNewJobs();
        } catch (RuntimeException e) {
            problems.add("scoring: " + e.getMessage());
        }
        problems.forEach(p -> log.warn("search: {}", p));
        settings.set(REPORT, json.writeValueAsString(
                new SearchReport(Instant.now().truncatedTo(ChronoUnit.SECONDS).toString(), added, problems)));
    }

    @Override
    public Optional<SearchReport> lastReport() {
        String text = settings.get(REPORT, "");
        return text.isBlank() ? Optional.empty() : Optional.of(json.readValue(text, SearchReport.class));
    }

    /** Your own queries from the settings; written from your resume by the agent the first time. */
    private List<String> queries() {
        List<String> mine = settings.get("search_queries", "").lines().map(String::strip).filter(q -> !q.isEmpty()).toList();
        if (!mine.isEmpty()) {
            return mine;
        }
        String resume = settings.get("resume_master", "");
        if (resume.isBlank()) {
            throw new IllegalStateException("there are no search queries and no resume to write them from");
        }
        String reply = claude.ask("queries", "PREFERENCES:\n" + settings.get("preferences", "") + "\n\nMASTER RESUME:\n" + resume);
        List<String> written = json.readValue(reply.substring(reply.indexOf('['), reply.lastIndexOf(']') + 1), new TypeReference<>() {
        });
        settings.set("search_queries", String.join("\n", written));
        return written;
    }

    private boolean save(FoundJob found) {
        if (found.title().isBlank() || found.company().isBlank() || !found.url().matches("(?i)https?://.+")) {
            return false;
        }
        String key = Job.dedupeKey(found.company(), found.title(), found.location());
        if (jobs.existsByDedupeKey(key)) {
            return false;
        }
        jobs.save(Job.found(found));
        return true;
    }
}
