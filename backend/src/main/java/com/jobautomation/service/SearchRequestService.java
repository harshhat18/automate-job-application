package com.jobautomation.service;

/** Puts a search in the queue. */
public interface SearchRequestService {

    /** False when one is already waiting. */
    boolean request();
}
