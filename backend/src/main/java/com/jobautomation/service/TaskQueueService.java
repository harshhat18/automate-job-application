package com.jobautomation.service;

import java.util.List;
import java.util.Optional;

import com.jobautomation.entity.Task;

public interface TaskQueueService {

    Task enqueue(String type, Integer jobId);

    /** Takes the oldest waiting task and marks it running. */
    Optional<Task> claimNext();

    /** Runs one task. Returns false when nothing was waiting. */
    boolean processOne();

    /** A task still "running" at start-up was cut off when the app stopped. Put it back in line. */
    void recover();

    /** The 50 newest tasks. */
    List<Task> latest();
}
