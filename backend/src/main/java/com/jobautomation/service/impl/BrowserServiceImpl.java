package com.jobautomation.service.impl;

import java.nio.file.Path;

import com.jobautomation.browser.BlockedSites;
import com.jobautomation.browser.BrowserSession;
import com.jobautomation.service.BrowserService;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.Route;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class BrowserServiceImpl implements BrowserService {

    private final Path profileDir;
    private final boolean showWindows;

    BrowserServiceImpl(@Value("${app.data-dir}") String dataDir, @Value("${app.browser.show-windows}") boolean showWindows) {
        this.profileDir = Path.of(dataDir, "browser-profile");
        this.showWindows = showWindows;
    }

    // A new Playwright each time: its objects must stay on the thread that made them.
    @Override
    public BrowserSession open(boolean visible) {
        Playwright playwright = Playwright.create();
        try {
            BrowserContext context = playwright.chromium()
                    .launch(new BrowserType.LaunchOptions().setHeadless(!visible || !showWindows))
                    .newContext();
            return session(playwright, context, visible);
        } catch (RuntimeException e) {
            playwright.close();
            throw e;
        }
    }

    @Override
    public BrowserSession openSignedIn() {
        Playwright playwright = Playwright.create();
        try {
            BrowserContext context = playwright.chromium().launchPersistentContext(profileDir,
                    new BrowserType.LaunchPersistentContextOptions().setHeadless(!showWindows).setViewportSize(null));
            return session(playwright, context, true);
        } catch (RuntimeException e) {
            playwright.close();
            throw e;
        }
    }

    private BrowserSession session(Playwright playwright, BrowserContext context, boolean visible) {
        context.route(BlockedSites::matches, Route::abort);
        return new BrowserSession(playwright, context.pages().isEmpty() ? context.newPage() : context.pages().get(0), visible);
    }
}
