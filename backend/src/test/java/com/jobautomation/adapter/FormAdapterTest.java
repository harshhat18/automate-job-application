package com.jobautomation.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.jobautomation.adapter.impl.AshbyAdapter;
import com.jobautomation.adapter.impl.GreenhouseAdapter;
import com.jobautomation.adapter.impl.LeverAdapter;
import com.jobautomation.dto.FieldAnswer;
import com.jobautomation.dto.Profile;
import com.jobautomation.dto.Question;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FormAdapterTest {

    static final String ID = "0f8fad5b-d9cb-469f-a165-70867728950e";

    @TempDir Path dir;

    @Test
    void eachSiteIsRecognisedByItsLinkOnly() {
        assertThat(new GreenhouseAdapter().detects("https://job-boards.greenhouse.io/acme/jobs/123")).isTrue();
        assertThat(new LeverAdapter().detects("https://jobs.lever.co/acme/" + ID)).isTrue();
        assertThat(new AshbyAdapter().detects("https://jobs.ashbyhq.com/acme/" + ID)).isTrue();
        assertThat(new LeverAdapter().detects("https://example.com/jobs.lever.co/acme/" + ID)).isFalse();
    }

    @Test
    void theFormAddressDropsTracking() {
        assertThat(new LeverAdapter().formUrl("https://jobs.lever.co/acme/" + ID + "/?utm_source=x"))
                .isEqualTo("https://jobs.lever.co/acme/" + ID + "/apply");
        assertThat(new AshbyAdapter().formUrl("https://jobs.ashbyhq.com/acme/" + ID + "/application"))
                .isEqualTo("https://jobs.ashbyhq.com/acme/" + ID + "/application");
    }

    @Test
    void optionTextWithSymbolsStillMatchesInTheBrowser() {
        try (Playwright playwright = Playwright.create()) {
            Page page = playwright.chromium().launch().newPage();
            page.setContent("<button>Yes (C++ / 3+ years) [a.b]?</button>");
            assertThat(page.locator("button").filter(new com.microsoft.playwright.Locator.FilterOptions()
                    .setHasText(FormText.exact("Yes (C++ / 3+ years) [a.b]?"))).count()).isEqualTo(1);
        }
    }

    @Test
    void leverFormIsReadFilledAndConfirmed() throws Exception {
        Path resume = Files.writeString(dir.resolve("resume.pdf"), "made up");
        Profile profile = new Profile("Asha Test", "asha@example.com", "", "", "", "", "", "", "", "", "");
        try (Playwright playwright = Playwright.create()) {
            Page page = playwright.chromium().launch().newPage();
            page.setContent("""
                    <input name="resume" type="file"><input name="name"><input name="email"><input type="hidden" name="resumeStorageId" value="1">
                    <div class="application-question"><div class="application-label">Current company✱</div><input name="org" required></div>
                    <div class="application-question custom-question"><div class="application-label">Need a visa?</div>
                      <label><input type="radio" name="visa" value="y">Yes</label><label><input type="radio" name="visa" value="n">No</label></div>
                    <button id="btn-submit" onclick="document.body.innerHTML='<h1>Thanks for applying!</h1>'">Submit</button>""");
            LeverAdapter lever = new LeverAdapter();
            List<Question> questions = lever.readQuestions(page, profile);
            assertThat(questions).extracting(Question::label).containsExactly("Current company", "Need a visa?");
            assertThat(questions.get(1).options()).containsExactly("Yes", "No");

            List<String> failed = lever.fill(page, profile, resume, questions,
                    List.of(new FieldAnswer("org", "Practice Co", "resume"), new FieldAnswer("visa", "No", "user")));
            assertThat(failed).isEmpty();
            assertThat(page.locator("[name=org]").inputValue()).isEqualTo("Practice Co");
            assertThat(page.locator("[value=n]").isChecked()).isTrue();
            assertThat(lever.submit(page, true).proof()).isEqualTo("Thanks for applying!");
        }
    }
}
