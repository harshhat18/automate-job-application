package com.jobautomation.browser;

import static org.assertj.core.api.Assertions.assertThat;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;

import org.junit.jupiter.api.Test;

class BrowserRulesTest {

    @Test
    void blockedSitesAreMatchedByHostOnly() {
        assertThat(BlockedSites.matches("https://www.linkedin.com/jobs/1")).isTrue();
        assertThat(BlockedSites.matches("https://in.indeed.com/x")).isTrue();
        assertThat(BlockedSites.matches("https://naukri.com/x")).isTrue();
        assertThat(BlockedSites.matches("https://example.com/?from=linkedin.com")).isFalse();
    }

    @Test
    void anOpenCaptchaNeedsAPersonButTheSmallBadgeDoesNot() {
        try (Playwright playwright = Playwright.create()) {
            Page page = playwright.chromium().launch().newPage();
            page.setContent("<iframe src='about:blank#recaptcha' style='width:70px;height:60px'></iframe>");
            assertThat(SubmitButton.needsHuman(page)).isFalse();
            page.setContent("<iframe src='about:blank#hcaptcha' style='width:302px;height:76px'></iframe>");
            assertThat(SubmitButton.needsHuman(page)).isTrue();
        }
    }
}
