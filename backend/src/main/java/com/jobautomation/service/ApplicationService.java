package com.jobautomation.service;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.jobautomation.dto.ApplicationView;
import com.jobautomation.dto.ApplyNowResult;

/** What you do to an application: start it, answer it, send it or cancel it. */
public interface ApplicationService {

    ApplyNowResult applyNow(String url);

    ApplyNowResult applyNow(Integer jobId);

    /** Sends a filled form, keeping any answers you edited. False if it is not waiting for your review. */
    boolean submit(Integer jobId, Map<String, String> edits);

    /** False if it can no longer be cancelled. */
    boolean cancel(Integer jobId);

    /** Saves what you typed for open questions. True when all are answered and the form is queued again. */
    boolean answer(Integer jobId, Map<String, String> values);

    List<ApplicationView> list();

    Optional<ApplicationView> find(Integer jobId);

    /** The picture of the filled form, only if it is inside the data folder. */
    Optional<Path> screenshot(Integer jobId);

    /** The pictures kept for one job, such as apply, confirmation or step1. */
    List<String> screenshotNames(Integer jobId);

    Optional<Path> screenshot(Integer jobId, String name);
}
