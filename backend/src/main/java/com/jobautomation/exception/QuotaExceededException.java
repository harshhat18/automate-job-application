package com.jobautomation.exception;

import java.time.LocalDateTime;

/** A handler throws this when a daily or monthly limit is used up. The task waits without losing an attempt. */
public class QuotaExceededException extends RuntimeException {

    private final transient LocalDateTime retryAt;

    public QuotaExceededException(String source, LocalDateTime retryAt) {
        super(source + " quota used up, will retry at " + retryAt + " UTC");
        this.retryAt = retryAt;
    }

    public LocalDateTime retryAt() {
        return retryAt;
    }
}
