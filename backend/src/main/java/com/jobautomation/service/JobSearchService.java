package com.jobautomation.service;

import java.util.Optional;

import com.jobautomation.dto.SearchReport;

/** Asks every source for jobs and saves the new ones. */
public interface JobSearchService {

    void search();

    Optional<SearchReport> lastReport();
}
