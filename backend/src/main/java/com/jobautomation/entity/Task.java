package com.jobautomation.entity;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.jobautomation.converter.TaskStatusConverter;
import com.jobautomation.converter.UtcTextConverter;
import com.jobautomation.enums.TaskStatus;

/** One row of the queue: a piece of slow work waiting to be done. */
@Entity
@Table(name = "tasks")
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private String type;

    @Column(name = "job_id")
    private Integer jobId;

    @Convert(converter = TaskStatusConverter.class)
    private TaskStatus status = TaskStatus.QUEUED;

    private int attempts;

    @Column(name = "run_after")
    @Convert(converter = UtcTextConverter.class)
    private LocalDateTime runAfter = now();

    private String error;

    protected Task() {
        // JPA needs an empty constructor
    }

    public Task(String type, Integer jobId) {
        this.type = type;
        this.jobId = jobId;
    }

    public static LocalDateTime now() {
        return LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.SECONDS);
    }

    public void done() {
        status = TaskStatus.DONE;
        error = null;
    }

    public void fail(String message) {
        status = TaskStatus.FAILED;
        error = message;
    }

    public void retryAt(LocalDateTime when, String message) {
        status = TaskStatus.QUEUED;
        runAfter = when;
        error = message;
    }

    /** Waiting for a limit to reset is not a failure, so give the attempt back. */
    public void waitUntil(LocalDateTime when, String message) {
        attempts--;
        retryAt(when, message);
    }

    public Integer getId() { return id; }
    public String getType() { return type; }
    public Integer getJobId() { return jobId; }
    public TaskStatus getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public LocalDateTime getRunAfter() { return runAfter; }
    public String getError() { return error; }
}
