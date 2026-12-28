package com.jobautomation.service;

import java.util.Optional;
import java.util.function.Consumer;

import com.jobautomation.dto.FillResult;
import com.jobautomation.dto.FormRequest;
import com.jobautomation.dto.GuidedResult;
import com.microsoft.playwright.Page;

/** Forms on company sites that have no adapter of their own. It never types a password or presses Next. */
public interface CompanySiteService {

    /**
     * Fills the form out of sight, and sends it only when beforeSubmit is given (you approved it).
     * Empty when the site needs you in a window: a sign-in, several pages, or no form we recognise.
     */
    Optional<FillResult> fillHidden(Page page, String url, FormRequest request, Consumer<Page> onLoad, Runnable beforeSubmit);

    /** In a window: you click through, sign in and press Submit; the plain fields are filled for you. */
    GuidedResult guide(Page page, FormRequest request, boolean goToForm, long waitMs);
}
