package com.jobautomation.adapter.impl;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import com.jobautomation.adapter.FormAdapter;
import com.jobautomation.adapter.FormText;
import com.jobautomation.browser.SubmitButton;
import com.jobautomation.dto.FieldAnswer;
import com.jobautomation.dto.Profile;
import com.jobautomation.dto.Question;
import com.jobautomation.dto.SubmitResult;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

import org.springframework.stereotype.Component;

/** job-boards.greenhouse.io/(company)/jobs/(id) */
@Component
public class GreenhouseAdapter implements FormAdapter {

    private static final Pattern URL = Pattern.compile("^https://(job-boards|boards)\\.greenhouse\\.io/[^/]+/jobs/\\d+");
    private static final Set<String> STANDARD = Set.of("first_name", "last_name", "email", "phone", "resume", "cover_letter");
    private static final Set<String> DEMOGRAPHIC = Set.of("country", "gender", "hispanic_ethnicity", "veteran_status", "disability_status", "race");
    private static final Pattern DONE = Pattern.compile("thank you for applying|application has been submitted|we have received your application", Pattern.CASE_INSENSITIVE);

    @Override
    public boolean detects(String url) {
        return url != null && URL.matcher(url).find();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Question> readQuestions(Page page, Profile profile) {
        page.locator("#first_name").waitFor(new Locator.WaitForOptions().setTimeout(20_000));
        List<Map<String, Object>> raw = (List<Map<String, Object>>) page.evaluate("""
                () => [...document.querySelectorAll('form input, form textarea, form select')].map((e) => ({
                  id: e.id, tag: e.tagName, type: e.type, role: e.getAttribute('role'),
                  label: (e.id && document.querySelector(`label[for="${CSS.escape(e.id)}"]`)?.innerText || '').trim(),
                  required: e.required || e.getAttribute('aria-required') === 'true',
                }))""");
        List<Question> questions = new ArrayList<>();
        for (Map<String, Object> field : raw) {
            String id = (String) field.get("id");
            if (id == null || STANDARD.contains(id) || !(id.matches("question_\\d+") || DEMOGRAPHIC.contains(id))) {
                continue;
            }
            String text = (String) field.get("label");
            boolean required = Boolean.TRUE.equals(field.get("required")) || text.endsWith("*");
            String label = text.replaceFirst("\\*$", "").strip();
            if ("combobox".equals(field.get("role")) || "SELECT".equals(field.get("tag"))) {
                questions.add(new Question(id, label, required, "select", readOptions(page, id)));
            } else if ("checkbox".equals(field.get("type"))) {
                questions.add(new Question(id, label, required, "checkbox", List.of()));
            } else {
                questions.add(new Question(id, label, required, "TEXTAREA".equals(field.get("tag")) ? "textarea" : "text", null));
            }
        }
        return questions;
    }

    // Drop-downs: open one, read ITS options (the page also holds a hidden phone-country list), close it.
    private static Locator options(Page page, String id) {
        return page.locator("[id=\"react-select-" + id + "-listbox\"] [role=option]");
    }

    private static List<String> readOptions(Page page, String id) {
        page.locator("#" + id).click();
        try {
            options(page, id).first().waitFor(new Locator.WaitForOptions().setTimeout(3000));
        } catch (RuntimeException e) {
            // no options appeared
        }
        List<String> found = options(page, id).allInnerTexts().stream().map(String::strip).filter(t -> !t.isEmpty()).toList();
        page.keyboard().press("Escape");
        return found;
    }

    @Override
    public List<String> fill(Page page, Profile profile, Path resume, List<Question> questions, List<FieldAnswer> answers) {
        page.locator("#first_name").fill(FormText.firstName(profile.name()));
        page.locator("#last_name").fill(FormText.lastName(profile.name()));
        page.locator("#email").fill(profile.email());
        if (!profile.phone().isEmpty()) {
            page.locator("#phone").fill(profile.phone());
        }
        page.locator("#resume").setInputFiles(resume);

        List<String> failed = new ArrayList<>();
        Map<String, String> byId = FormText.byId(answers);
        for (Question q : questions) {
            String answer = byId.get(q.id());
            if (FormText.missing(answer)) {
                if (q.required()) {
                    failed.add(q.id());
                }
                continue;
            }
            try {
                Locator field = page.locator("#" + q.id());
                if ("select".equals(q.type())) {
                    field.click();
                    options(page, q.id()).filter(new Locator.FilterOptions().setHasText(FormText.exact(answer))).first()
                            .click(new Locator.ClickOptions().setTimeout(3000));
                } else if ("checkbox".equals(q.type())) {
                    if (answer.matches("(?i)yes|true")) {
                        field.check();
                    }
                } else {
                    field.fill(answer);
                }
            } catch (RuntimeException e) {
                failed.add(q.id());
            }
        }
        return failed;
    }

    @Override
    public SubmitResult submit(Page page, boolean hidden) {
        Locator button = page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(Pattern.compile("submit application", Pattern.CASE_INSENSITIVE)));
        return SubmitButton.press(page, button, () -> page.getByText(DONE).first().isVisible() ? page.getByText(DONE).first().innerText() : null,
                hidden, 30_000, "no confirmation seen: the form may have errors");
    }
}
