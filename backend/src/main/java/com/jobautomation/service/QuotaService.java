package com.jobautomation.service;

public interface QuotaService {

    /** Counts one call, or returns false when today's limit is used up. Ask right before the request. */
    boolean tryUse(String source, int dailyLimit);

    /** The same, for a source that also has a limit per month. */
    boolean tryUse(String source, int dailyLimit, int monthlyLimit);
}
