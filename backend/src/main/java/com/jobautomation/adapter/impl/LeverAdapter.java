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

import org.springframework.stereotype.Component;

/** jobs.lever.co/(company)/(id)/apply */
@Component
public class LeverAdapter implements FormAdapter {

    private static final Pattern URL = Pattern.compile("^https://jobs\\.lever\\.co/[^/]+/[0-9a-f-]{36}", Pattern.CASE_INSENSITIVE);
    private static final Pattern DONE = Pattern.compile("thanks for applying|application (has been )?submitted|we.ve received your application", Pattern.CASE_INSENSITIVE);

    @Override
    public boolean detects(String url) {
        return url != null && URL.matcher(url).find();
    }

    @Override
    public String formUrl(String url) {
        return FormText.withLastPart(url, "apply");
    }

    private static Locator named(Page page, String name) {
        return page.locator("[name=\"" + name + "\"]");
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Question> readQuestions(Page page, Profile profile) {
        page.locator("input[name=email]").waitFor(new Locator.WaitForOptions().setTimeout(20_000));
        List<Map<String, Object>> raw = (List<Map<String, Object>>) page.evaluate("""
                () => [...document.querySelectorAll('.application-question')].map((b) => {
                  const inputs = [...b.querySelectorAll('input:not([type=hidden]), select, textarea')];
                  const first = inputs[0];
                  return {
                    custom: b.classList.contains('custom-question'),
                    label: b.querySelector('.application-label')?.innerText ?? '',
                    name: first?.name ?? '', tag: first?.tagName ?? '', type: first?.type ?? '', required: inputs.some((i) => i.required),
                    options: first?.tagName === 'SELECT' ? [...first.options].map((o) => o.text.trim()).filter((t) => t && t !== 'Select...')
                      : inputs.filter((i) => i.type === 'radio').map((i) => (i.closest('label')?.innerText ?? '').trim()),
                  };
                })""");
        List<Question> questions = new ArrayList<>();
        for (Map<String, Object> block : raw) {
            String name = (String) block.get("name");
            // org = "Current company", required on every Lever form
            if (name.isEmpty() || !(Boolean.TRUE.equals(block.get("custom")) || "org".equals(name))) {
                continue;
            }
            String label = ((String) block.get("label")).replaceAll("[✱*]", "").replaceAll("\\s+", " ").strip();
            boolean required = Boolean.TRUE.equals(block.get("required"));
            if ("radio".equals(block.get("type")) || "SELECT".equals(block.get("tag"))) {
                questions.add(new Question(name, label, required, "select", (List<String>) block.get("options")));
            } else if ("checkbox".equals(block.get("type"))) {
                questions.add(new Question(name, label, required, "unsupported", List.of())); // multi-select: by hand
            } else {
                questions.add(new Question(name, label, required, "TEXTAREA".equals(block.get("tag")) ? "textarea" : "text", null));
            }
        }
        return questions;
    }

    @Override
    public List<String> fill(Page page, Profile profile, Path resume, List<Question> questions, List<FieldAnswer> answers) {
        // Lever reads the resume and fills some fields itself, so upload first and let it finish.
        page.locator("input[name=resume]").setInputFiles(resume);
        try {
            page.waitForFunction("() => document.querySelector('[name=resumeStorageId]')?.value", null,
                    new Page.WaitForFunctionOptions().setTimeout(25_000));
        } catch (RuntimeException e) {
            // carry on: the fields are typed below anyway
        }
        named(page, "name").fill(profile.name());
        named(page, "email").fill(profile.email());
        if (!profile.phone().isEmpty()) {
            named(page, "phone").fill(profile.phone());
        }
        for (String[] link : new String[][] {{profile.linkedin(), "urls[LinkedIn]"}, {profile.github(), "urls[GitHub]"}}) {
            if (!link[0].isEmpty() && named(page, link[1]).count() > 0) {
                named(page, link[1]).fill(link[0]);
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
                Locator field = named(page, q.id());
                if (!"select".equals(q.type())) {
                    field.fill(answer);
                } else if ("SELECT".equals(field.first().evaluate("e => e.tagName"))) {
                    field.selectOption(new com.microsoft.playwright.options.SelectOption().setLabel(answer));
                } else {
                    page.locator("label").filter(new Locator.FilterOptions().setHas(page.locator("input[name=\"" + q.id() + "\"]")))
                            .filter(new Locator.FilterOptions().setHasText(FormText.exact(answer))).first()
                            .click(new Locator.ClickOptions().setTimeout(3000));
                }
            } catch (RuntimeException e) {
                failed.add(q.id());
            }
        }
        return failed;
    }

    /** Lever protects Submit with a CAPTCHA. If it shows a puzzle, a window opens and you solve it. */
    @Override
    public SubmitResult submit(Page page, boolean hidden) {
        return SubmitButton.press(page, page.locator("#btn-submit"),
                () -> page.getByText(DONE).first().isVisible() ? page.getByText(DONE).first().innerText() : null,
                hidden, hidden ? 45_000 : 180_000, hidden ? "no confirmation seen: the form may have errors"
                        : "no confirmation within 3 minutes: the CAPTCHA was not solved, or the form has errors");
    }
}
