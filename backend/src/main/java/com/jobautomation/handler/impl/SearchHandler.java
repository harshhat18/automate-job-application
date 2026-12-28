package com.jobautomation.handler.impl;

import com.jobautomation.entity.Task;
import com.jobautomation.handler.TaskHandler;
import com.jobautomation.service.JobSearchService;

import org.springframework.stereotype.Component;

@Component
public class SearchHandler implements TaskHandler {

    private final JobSearchService search;

    SearchHandler(JobSearchService search) {
        this.search = search;
    }

    @Override
    public String type() {
        return "search";
    }

    @Override
    public void handle(Task task) {
        search.search();
    }
}
