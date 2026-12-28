package com.jobautomation.controller;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import com.jobautomation.dto.ApplicationView;
import com.jobautomation.dto.ApplyNowRequest;
import com.jobautomation.dto.ApplyNowResult;
import com.jobautomation.service.ApplicationService;

import jakarta.validation.Valid;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class ApplicationController {

    private final ApplicationService applications;

    ApplicationController(ApplicationService applications) {
        this.applications = applications;
    }

    @PostMapping("/apply")
    ApplyNowResult applyToLink(@Valid @RequestBody ApplyNowRequest body) {
        return applications.applyNow(body.url());
    }

    @PostMapping("/jobs/{jobId}/apply")
    ApplyNowResult applyToJob(@PathVariable Integer jobId) {
        return applications.applyNow(jobId);
    }

    @GetMapping("/applications")
    List<ApplicationView> list() {
        return applications.list();
    }

    @GetMapping("/applications/{jobId}")
    ApplicationView one(@PathVariable Integer jobId) {
        return applications.find(jobId).orElseThrow(() -> new NoSuchElementException("no application for this job"));
    }

    @GetMapping(path = "/applications/{jobId}/screenshot", produces = MediaType.IMAGE_PNG_VALUE)
    Resource screenshot(@PathVariable Integer jobId, @RequestParam(required = false) String name) {
        Path file = (name == null ? applications.screenshot(jobId) : applications.screenshot(jobId, name))
                .orElseThrow(() -> new NoSuchElementException("no screenshot"));
        return new FileSystemResource(file);
    }

    @GetMapping("/applications/{jobId}/screenshots")
    List<String> screenshots(@PathVariable Integer jobId) {
        return applications.screenshotNames(jobId);
    }

    /** The body may hold answers you edited: {"question id": "value"}. */
    @PostMapping("/applications/{jobId}/submit")
    void submit(@PathVariable Integer jobId, @RequestBody(required = false) Map<String, String> edits) {
        require(applications.submit(jobId, edits == null ? Map.of() : edits), "this application is not waiting for your review");
    }

    @PostMapping("/applications/{jobId}/cancel")
    void cancel(@PathVariable Integer jobId) {
        require(applications.cancel(jobId), "this application can no longer be cancelled");
    }

    @PostMapping("/applications/{jobId}/answers")
    void answers(@PathVariable Integer jobId, @RequestBody Map<String, String> values) {
        require(applications.answer(jobId, values), "some required questions still have no valid answer");
    }

    private static void require(boolean done, String otherwise) {
        if (!done) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, otherwise);
        }
    }
}
