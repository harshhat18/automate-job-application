package com.jobautomation.controller;

import com.jobautomation.dto.ResearchView;
import com.jobautomation.service.ResearchRequestService;
import com.jobautomation.service.ResearchService;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Company notes and message drafts. There is no "send" here on purpose. */
@RestController
@RequestMapping("/api/jobs/{jobId}/research")
public class ResearchController {

    private final ResearchService research;
    private final ResearchRequestService requests;

    ResearchController(ResearchService research, ResearchRequestService requests) {
        this.research = research;
        this.requests = requests;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    void start(@PathVariable Integer jobId) {
        requests.request(jobId);
    }

    @GetMapping
    ResearchView view(@PathVariable Integer jobId) {
        return research.view(jobId);
    }
}
