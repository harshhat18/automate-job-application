package com.jobautomation.browser;

import java.nio.file.Path;

import com.microsoft.playwright.Page;

/** Messages and pictures. Neither may ever break an application, so their errors are ignored. */
public final class PageTools {

    private static final String HIDE_NOTICE = "#jaq-notice{display:none!important}";

    private PageTools() {
    }

    /** A message bar at the top of a window, so it never waits or closes without saying why. */
    public static void notice(Page page, String text, int holdMs) {
        try {
            page.evaluate(PageScripts.NOTICE, "Job Automation: " + text);
            if (holdMs > 0) {
                page.waitForTimeout(holdMs);
            }
        } catch (RuntimeException e) {
            // the page is changing or was closed
        }
    }

    public static void notice(Page page, String text) {
        notice(page, text, 0);
    }

    public static void screenshot(Page page, Path file) {
        try {
            page.screenshot(new Page.ScreenshotOptions().setPath(file).setFullPage(true).setStyle(HIDE_NOTICE));
        } catch (RuntimeException e) {
            // no picture is better than a failed application
        }
    }
}
