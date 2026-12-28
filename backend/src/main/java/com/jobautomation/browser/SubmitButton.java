package com.jobautomation.browser;

import java.util.function.Supplier;

import com.jobautomation.dto.SubmitResult;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.BoundingBox;

/** Presses Submit once and finds out what happened. */
public final class SubmitButton {

    private static final String CAPTCHA = "iframe[src*=\"hcaptcha\"], iframe[src*=\"recaptcha\"], iframe[src*=\"challenges.cloudflare\"]";

    private SubmitButton() {
    }

    /** Is a CAPTCHA waiting for a person? The small corner badge and hidden helper frames don't count. */
    public static boolean needsHuman(Page page) {
        try {
            for (Locator frame : page.locator(CAPTCHA).all()) {
                if (!frame.isVisible()) {
                    continue;
                }
                BoundingBox box = frame.boundingBox();
                if (box != null && box.y > -500 && box.width >= 290 && box.height >= 60) {
                    return true;
                }
            }
        } catch (RuntimeException e) {
            // the page is changing
        }
        return false;
    }

    /**
     * @param proof returns the confirmation text once the site shows it, otherwise null
     * @param hidden true when nobody can see the window: a CAPTCHA then ends the wait, and nothing was sent
     */
    public static SubmitResult press(Page page, Locator button, Supplier<String> proof, boolean hidden, int waitMs, String stuck) {
        if (hidden && needsHuman(page)) {
            return SubmitResult.needsPerson();
        }
        try {
            button.click();
            long end = System.currentTimeMillis() + waitMs;
            while (System.currentTimeMillis() < end) {
                String seen = null;
                try {
                    seen = proof.get();
                } catch (RuntimeException e) {
                    // the page is changing: look again
                }
                if (seen != null) {
                    return SubmitResult.sent(seen);
                }
                if (hidden && needsHuman(page)) {
                    return SubmitResult.needsPerson();
                }
                page.waitForTimeout(500);
            }
        } catch (RuntimeException e) {
            return SubmitResult.failed(e.getMessage()); // never retried: the click may have gone through
        }
        return SubmitResult.failed(stuck);
    }
}
