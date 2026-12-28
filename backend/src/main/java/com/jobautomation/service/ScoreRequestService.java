package com.jobautomation.service;

/** Puts scoring in the queue. */
public interface ScoreRequestService {

    /** False when it is already waiting. */
    boolean request();
}
