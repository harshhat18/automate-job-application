package com.jobautomation.controller;

import java.util.List;

import com.jobautomation.dto.JobDetail;
import com.jobautomation.dto.JobView;
import com.jobautomation.dto.SearchReport;
import com.jobautomation.enums.JobStatus;
import com.jobautomation.service.JobSearchService;
import com.jobautomation.service.ScoreRequestService;
import com.jobautomation.service.JobService;
import com.jobautomation.service.SearchRequestService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class JobController {

    private final JobService jobs;
    private final JobSearchService search;
    private final SearchRequestService requests;
    private final ScoreRequestService scoreRequests;

    JobController(JobService jobs, JobSearchService search, SearchRequestService requests,
            ScoreRequestService scoreRequests) {
        this.jobs = jobs;
        this.search = search;
        this.requests = requests;
        this.scoreRequests = scoreRequests;
    }

    /** Newest jobs, or with ?status=SHORTLISTED the best ones first. ?q= looks in company and title. */
    @GetMapping("/jobs")
    List<JobView> jobs(@RequestParam(required = false) JobStatus status, @RequestParam(required = false) String q) {
        if (q != null && !q.isBlank()) {
            return jobs.search(q.strip(), status);
        }
        return status == null ? jobs.latest() : jobs.withStatus(status);
    }

    @GetMapping("/jobs/{jobId}")
    JobDetail job(@PathVariable Integer jobId) {
        return jobs.detail(jobId);
    }

    @PostMapping("/score")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void score() {
        scoreRequests.request();
    }

    @PostMapping("/search")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void search() {
        requests.request();
    }

    @GetMapping("/search")
    ResponseEntity<SearchReport> lastSearch() {
        return ResponseEntity.of(search.lastReport());
    }
}
