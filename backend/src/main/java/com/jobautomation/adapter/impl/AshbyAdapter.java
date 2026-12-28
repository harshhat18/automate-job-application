package com.jobautomation.adapter.impl;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
import com.microsoft.playwright.options.SelectOption;

import org.springframework.stereotype.Component;

/** jobs.ashbyhq.com/(company)/(id)/application */
@Component
public class AshbyAdapter implements FormAdapter {

    private static final Pattern URL = Pattern.compile("^https://jobs\\.ashbyhq\\.com/[^/]+/[0-9a-f-]{36}", Pattern.CASE_INSENSITIVE);
    private static final Pattern DONE = Pattern.compile(
            "application (has been |was )?(successfully )?submitted|thank you for (applying|your application)|successfully submitted",
            Pattern.CASE_INSENSITIVE);
    private static final String ENTRY = "[class*=\"ashby-application-form-field-entry\"]";

    @Override
    public boolean detects(String url) {
        return url != null && URL.matcher(url).find();
    }

    @Override
    public String formUrl(String url) {
        return FormText.withLastPart(url, "application");
    }

    private static Locator entry(Page page, String id) {
        return page.locator(ENTRY + "[data-field-path=\"" + id + "\"]");
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Question> readQuestions(Page page, Profile profile) {
        page.locator("input[type=file]").first().waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.ATTACHED).setTimeout(25_000));
        List<Map<String, Object>> raw = (List<Map<String, Object>>) page.evaluate("""
                (entry) => [...document.querySelectorAll(entry)].map((e) => {
                  const label = e.querySelector('label');
                  const q = (s) => [...e.querySelectorAll(s)];
                  return {
                    id: e.getAttribute('data-field-path') ?? '', label: label?.innerText ?? '', required: !!label && /_required_/.test(label.className),
                    tel: q('input[type=tel]').length > 0, file: q('input[type=file]').length > 0,
                    yesNo: q('button[data-option]').map((b) => b.innerText.trim()),
                    radios: q('input[type=radio]').map((i) => (i.closest('label')?.innerText ?? '').trim()),
                    checkboxes: q('input[type=checkbox]').length > 0,
                    options: q('select option').map((o) => o.text.trim()).filter((t) => t && !/^select/i.test(t)),
                    isSelect: q('select').length > 0, combobox: q('input[role=combobox]').length > 0, textarea: q('textarea').length > 0,
                  };
                })""", ENTRY);
        List<Question> questions = new ArrayList<>();
        for (Map<String, Object> r : raw) {
            String id = (String) r.get("id");
            String label = ((String) r.get("label")).replaceAll("\\s+", " ").strip();
            // The phone entry also holds SMS consent radios: we leave those alone.
            if (id.isEmpty() || List.of("_systemfield_name", "_systemfield_email", "_systemfield_resume").contains(id) || yes(r, "tel")
                    || (label.toLowerCase().contains("linkedin") && !profile.linkedin().isEmpty())) {
                continue;
            }
            boolean required = yes(r, "required");
            List<String> yesNo = (List<String>) r.get("yesNo");
            List<String> radios = (List<String>) r.get("radios");
            if (yes(r, "file")) {
                questions.add(new Question(id, label, required, "unsupported", List.of())); // an extra upload needs you
            } else if (!yesNo.isEmpty()) {
                questions.add(new Question(id, label, required, "select", yesNo));
            } else if (yes(r, "isSelect")) {
                questions.add(new Question(id, label, required, "select", (List<String>) r.get("options")));
            } else if (!radios.isEmpty()) {
                questions.add(new Question(id, label, required, "select", radios));
            } else if (yes(r, "checkboxes")) {
                questions.add(new Question(id, label, required, "unsupported", List.of()));
            } else if (yes(r, "combobox")) {
                questions.add(new Question(id, label, required, "text", null, true));
            } else {
                questions.add(new Question(id, label, required, yes(r, "textarea") ? "textarea" : "text", null));
            }
        }
        return questions;
    }

    private static boolean yes(Map<String, Object> map, String key) {
        return Boolean.TRUE.equals(map.get(key));
    }

    @Override
    public List<String> fill(Page page, Profile profile, Path resume, List<Question> questions, List<FieldAnswer> answers) {
        // Ashby may fill fields from the resume, so upload first, give it a moment, then type over them.
        entry(page, "_systemfield_resume").locator("input[type=file]").setInputFiles(resume);
        page.waitForTimeout(3000);
        entry(page, "_systemfield_name").locator("input").fill(profile.name());
        entry(page, "_systemfield_email").locator("input").fill(profile.email());
        if (!profile.phone().isEmpty()) {
            page.locator(ENTRY + " input[type=tel]").first().fill(profile.phone());
        }
        if (!profile.linkedin().isEmpty()) {
            Locator field = page.locator(ENTRY)
                    .filter(new Locator.FilterOptions().setHas(page.locator("label",
                            new Page.LocatorOptions().setHasText(Pattern.compile("linkedin", Pattern.CASE_INSENSITIVE)))))
                    .locator("input[type=text]").first();
            if (field.count() > 0) {
                field.fill(profile.linkedin());
            }
        }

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
                if ("unsupported".equals(q.type())) {
                    failed.add(q.id());
                    continue;
                }
                Locator e = entry(page, q.id());
                if ("select".equals(q.type())) {
                    choose(e, answer);
                } else if (Boolean.TRUE.equals(q.lookup())) {
                    e.locator("input").fill(answer);
                    // A listed place must be picked: a typed-only value is rejected by the form.
                    page.locator("[role=option]").filter(new Locator.FilterOptions().setHasText(
                            Pattern.compile("^\\s*" + FormText.escape(answer), Pattern.CASE_INSENSITIVE))).first()
                            .click(new Locator.ClickOptions().setTimeout(5000));
                } else {
                    e.locator("input[type=text], input:not([type]), textarea").first().fill(answer);
                }
            } catch (RuntimeException ex) {
                failed.add(q.id());
            }
        }
        return failed;
    }

    private static void choose(Locator e, String answer) {
        Locator.FilterOptions match = new Locator.FilterOptions().setHasText(FormText.exact(answer));
        Locator.ClickOptions soon = new Locator.ClickOptions().setTimeout(3000);
        if (e.locator("select").count() > 0) {
            e.locator("select").selectOption(new SelectOption().setLabel(answer));
        } else if (e.locator("button[data-option]").count() > 0) {
            e.locator("button[data-option]").filter(match).first().click(soon);
        } else {
            e.locator("label").filter(match).first().click(soon);
        }
    }

    @Override
    public SubmitResult submit(Page page, boolean hidden) {
        Locator button = page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(Pattern.compile("submit application", Pattern.CASE_INSENSITIVE)));
        return SubmitButton.press(page, button, () -> page.getByText(DONE).first().isVisible() ? page.getByText(DONE).first().innerText() : null,
                hidden, 30_000, "no confirmation seen: the form may have errors");
    }
}
