package com.jobautomation.service;

public interface SheetRequestService {

    /** Queues a sync. False if one is already queued or running. */
    boolean requestSync();
}
