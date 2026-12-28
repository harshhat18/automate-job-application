package com.jobautomation.service.impl;

import static org.assertj.core.api.Assertions.assertThat;

import com.jobautomation.dto.Profile;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;

import org.junit.jupiter.api.Test;

class CompanySiteServiceImplTest {

    /** The first version once recorded "applied" on a blank form. */
    @Test
    void onlyAConfirmationWithoutAFormCounts() {
        try (Playwright playwright = Playwright.create()) {
            Page page = playwright.chromium().launch().newPage();
            page.setContent("<p>Thank you for your interest in Acme</p><input type=file>");
            assertThat(CompanySiteServiceImpl.confirmed(page)).isNull();
            page.setContent("<p>Thank you for applying</p><input type=file>");
            assertThat(CompanySiteServiceImpl.confirmed(page)).isNull();
            page.setContent("<p>Thank you for applying to Acme.</p>");
            assertThat(CompanySiteServiceImpl.confirmed(page)).isEqualTo("Thank you for applying to Acme.");
        }
    }

    @Test
    void profileFieldsAreRecognisedAndRealQuestionsAreNot() {
        Profile p = new Profile("Asha Rani Test", "a@example.com", "1", "", "", "Pune", "", "", "", "", "");
        assertThat(CompanySiteServiceImpl.profileValue("First name", p)).isEqualTo("Asha");
        assertThat(CompanySiteServiceImpl.profileValue("Last Name", p)).isEqualTo("Rani Test");
        assertThat(CompanySiteServiceImpl.profileValue("Email address", p)).isEqualTo("a@example.com");
        assertThat(CompanySiteServiceImpl.profileValue("Why do you want this job?", p)).isNull();
    }
}
