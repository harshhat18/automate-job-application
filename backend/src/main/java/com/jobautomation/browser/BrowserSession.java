package com.jobautomation.browser;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;

/** An open browser. Closing it closes everything that belongs to it. */
public record BrowserSession(Playwright playwright, Page page, boolean visible) implements AutoCloseable {

    @Override
    public void close() {
        playwright.close();
    }
}
