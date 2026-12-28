package com.jobautomation.service;

/** Scores new jobs against your resume with the Scout agent and shortlists the good ones. */
public interface ScoringService {

    /** Returns how many jobs were scored. */
    int scoreNewJobs();
}
