package com.jobautomation.service.impl;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.regex.Pattern;

import com.jobautomation.adapter.FormText;
import com.jobautomation.browser.BlockedSites;
import com.jobautomation.browser.FormState;
import com.jobautomation.browser.PageScripts;
import com.jobautomation.browser.PageTools;
import com.jobautomation.browser.SubmitButton;
import com.jobautomation.dto.FieldAnswer;
import com.jobautomation.dto.FillResult;
import com.jobautomation.dto.FormRequest;
import com.jobautomation.dto.GuidedResult;
import com.jobautomation.dto.Profile;
import com.jobautomation.dto.Question;
import com.jobautomation.dto.SubmitResult;
import com.jobautomation.exception.BlockedSiteException;
import com.jobautomation.service.CompanySiteService;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.SelectOption;
import com.microsoft.playwright.options.WaitForSelectorState;
import com.microsoft.playwright.options.WaitUntilState;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class CompanySiteServiceImpl implements CompanySiteService {

    private static final Logger log = LoggerFactory.getLogger(CompanySiteServiceImpl.class);
    private static final int MAX_STEPS = 8;
    // Not "thank you for your interest": blank application forms say that too.
    private static final Pattern DONE = ci("thanks? (you )?for (your )?applying|thank you for your application|application (has been )?(submitted|received|sent)|we.ve received your application");
    private static final Pattern APPLY = ci("^\\s*apply( now| here| online)?( (for|to) (this |the )?(job|role|position|opening))?\\s*$");
    private static final Pattern NEXT = ci("^\\s*(next|continue|save (and|&) (next|continue)|proceed)( step)?\\s*$");
    private static final Pattern SUBMIT = ci("(submit|send)( (my|your|the))? application");

    private static Pattern ci(String regex) {
        return Pattern.compile(regex, Pattern.CASE_INSENSITIVE);
    }

    /** Fields filled from the profile without asking the agent. Null when the label is a real question. */
    static String profileValue(String label, Profile p) {
        String[][] rules = {
                {"e-?mail", p.email()},
                {"first name|given name", FormText.firstName(p.name())},
                {"last name|surname|family name", FormText.lastName(p.name())},
                {"^(full |your |legal )?name\\b", p.name()},
                {"phone|mobile|contact number", p.phone()},
                {"linkedin", p.linkedin()},
                {"github", p.github()},
                {"^(current )?(city|location)\\b", p.city()},
        };
        for (String[] rule : rules) {
            if (ci(rule[0]).matcher(label).find()) {
                return rule[1];
            }
        }
        return null;
    }

    private static boolean formOpen(Page page) {
        return Boolean.TRUE.equals(page.evaluate(PageScripts.FORM_OPEN));
    }

    /** The confirmation sentence, or null. A page that still shows a form is never a confirmation. */
    static String confirmed(Page page) {
        String body;
        try {
            body = page.locator("body").innerText(new Locator.InnerTextOptions().setTimeout(5000));
        } catch (RuntimeException e) {
            return null;
        }
        String line = body.substring(0, Math.min(body.length(), 5000)).lines()
                .filter(l -> DONE.matcher(l).find()).findFirst().orElse(null);
        if (line == null || formOpen(page)) {
            return null;
        }
        line = line.strip();
        return line.substring(0, Math.min(line.length(), 200));
    }

    // Tags every visible, empty, fillable field with data-jaq and describes it.
    @SuppressWarnings("unchecked")
    private static Map<String, Object> readFields(Page page, String prefix) {
        return (Map<String, Object>) page.evaluate(PageScripts.READ_FIELDS, prefix);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> fields(Map<String, Object> read) {
        return (List<Map<String, Object>>) read.get("fields");
    }

    private static boolean is(Map<String, Object> field, String key) {
        return Boolean.TRUE.equals(field.get(key));
    }

    private static Locator tagged(Page page, String id) {
        return page.locator("[data-jaq=\"" + id + "\"]");
    }

    /** Did the value really stick? */
    private static boolean readBack(Locator at, String want) {
        try {
            Object value = at.evaluate("e => (e.tagName === 'SELECT' ? e.selectedOptions[0]?.text : e.value) ?? ''");
            return String.valueOf(value).strip().equals(want.strip());
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static boolean choose(Page page, String id, int option, boolean on) {
        try {
            return Boolean.TRUE.equals(page.locator("[data-jaq=\"" + id + "\"][data-jaqopt=\"" + option + "\"]")
                    .evaluate("(e, on) => { if (on && !e.checked) e.click(); return e.checked === on; }", on));
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Fills one page: resume and profile fields directly, everything else through the answerer. */
    @SuppressWarnings("unchecked")
    private void fillFields(Page page, List<Map<String, Object>> fields, FormState state, FormRequest request) {
        List<Question> ask = new ArrayList<>();
        for (Map<String, Object> f : fields) {
            String id = (String) f.get("id");
            String label = (String) f.get("label");
            Locator at = tagged(page, id);
            if (is(f, "file")) {
                if (!state.uploaded) {
                    boolean ok = false;
                    try {
                        at.setInputFiles(request.resume());
                        ok = Boolean.TRUE.equals(at.evaluate("e => e.files.length > 0"));
                    } catch (RuntimeException e) {
                        log.info("could not upload the resume: {}", e.getMessage());
                    }
                    state.uploaded = true;
                    state.filled.add(new FieldAnswer(id, request.resume().getFileName().toString(), "resume", "Resume upload", ok));
                }
                continue;
            }
            String known = f.get("choice") != null ? null : profileValue(label, request.profile());
            if (known != null) {
                if (!known.isEmpty()) {
                    try {
                        at.fill(known);
                    } catch (RuntimeException e) {
                        log.info("could not fill \"{}\"", label);
                    }
                    state.filled.add(new FieldAnswer(id, known, "profile", label, readBack(at, known)));
                }
                continue;
            }
            String type = is(f, "select") ? "select" : is(f, "textarea") ? "textarea" : "text";
            ask.add(new Question(id, label, is(f, "required"), type, (List<String>) f.get("options")));
        }
        if (ask.isEmpty()) {
            return;
        }
        state.questions.addAll(ask);
        for (FieldAnswer a : request.answerer().apply(ask)) {
            Question q = ask.stream().filter(x -> x.id().equals(a.id())).findFirst().orElse(null);
            if (q == null || FormText.missing(a.answer())) {
                continue;
            }
            Object choice = fields.stream().filter(x -> x.get("id").equals(a.id())).findFirst().orElseThrow().get("choice");
            boolean ok;
            if (choice != null) {
                boolean radio = "radio".equals(choice);
                ok = choose(page, a.id(), radio ? q.options().indexOf(a.answer()) : 0, radio || "Yes".equals(a.answer()));
            } else {
                Locator at = tagged(page, a.id());
                try {
                    if ("select".equals(q.type())) {
                        at.selectOption(new SelectOption().setLabel(a.answer()));
                    } else {
                        at.fill(a.answer());
                    }
                } catch (RuntimeException e) {
                    log.info("could not fill \"{}\"", q.label());
                }
                ok = readBack(at, a.answer());
            }
            state.filled.add(new FieldAnswer(a.id(), a.answer(), a.source(), q.label(), ok));
        }
        for (Question q : ask) {
            if (state.filled.stream().noneMatch(x -> x.id().equals(q.id()))) {
                state.filled.add(new FieldAnswer(q.id(), "", "unknown", q.label(), false)); // left for you
            }
        }
    }

    // What tells an application form from a search box: a file upload, or a "Submit application" button.
    private static Locator formMark(Page page) {
        return page.locator("input[type=file]").or(page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(SUBMIT))).first();
    }

    /** From a job page to its form, clicking Apply if needed (it may open a new tab). Null if there is none. */
    private static Page toForm(Page page, int waitMs) {
        Locator apply = page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName(APPLY))
                .or(page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(APPLY))).first();
        try {
            formMark(page).or(apply).first()
                    .waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.ATTACHED).setTimeout(waitMs));
        } catch (RuntimeException e) {
            // neither appeared
        }
        if (formMark(page).count() > 0) {
            return page;
        }
        // On an open form, "Apply" could be its submit button, so it is not clicked there.
        if (formOpen(page) || !apply.isVisible()) {
            return null;
        }
        List<Page> popups = new ArrayList<>();
        Consumer<Page> seen = popups::add;
        page.context().onPage(seen);
        try {
            apply.click(new Locator.ClickOptions().setTimeout(5000));
            long end = System.currentTimeMillis() + waitMs;
            while (System.currentTimeMillis() < end) {
                Page current = popups.isEmpty() ? page : popups.get(0);
                try {
                    if (formMark(current).count() > 0) {
                        return current;
                    }
                } catch (RuntimeException e) {
                    // still loading
                }
                page.waitForTimeout(200);
            }
            return null;
        } finally {
            page.context().offPage(seen);
        }
    }

    private static void refuseBlocked(Page page) {
        // shortcut: a redirect is only seen after it happened. Block it at network level if that ever matters.
        if (BlockedSites.matches(page.url())) {
            throw new BlockedSiteException();
        }
    }

    @Override
    public Optional<FillResult> fillHidden(Page start, String url, FormRequest request, Consumer<Page> onLoad, Runnable beforeSubmit) {
        start.navigate(url, new Page.NavigateOptions().setWaitUntil(WaitUntilState.DOMCONTENTLOADED).setTimeout(60_000));
        refuseBlocked(start);
        onLoad.accept(start);
        Page page = toForm(start, 8000);
        if (page == null) {
            return Optional.empty();
        }
        refuseBlocked(page);
        page.waitForTimeout(1000); // let the rest of the form appear
        if (page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(NEXT))
                .filter(new Locator.FilterOptions().setVisible(true)).count() > 0) {
            return Optional.empty();
        }
        Map<String, Object> read = readFields(page, "s0_");
        List<Map<String, Object>> fields = fields(read);
        if (is(read, "login") || fields.isEmpty()
                || fields.stream().anyMatch(f -> is(f, "required") && !is(f, "file") && ((String) f.get("label")).isEmpty())) {
            return Optional.empty();
        }
        FormState state = new FormState();
        fillFields(page, fields, state, request);
        PageTools.screenshot(page, request.shotDir().resolve("apply.png"));
        boolean left = ((Number) page.evaluate("""
                () => new Set([...document.querySelectorAll('input[type=radio]:required, input[type=checkbox]:required')]
                  .filter((e) => !(e.type === 'radio' ? document.querySelector(`input[name="${CSS.escape(e.name)}"]:checked`) : e.checked))
                  .map((e) => e.name || e.id)).size""")).intValue() > 0;
        boolean missing = state.questions.stream().anyMatch(q -> q.required()
                && state.filled.stream().noneMatch(a -> a.id().equals(q.id()) && Boolean.TRUE.equals(a.ok())));
        if (beforeSubmit == null) {
            return Optional.of(new FillResult(state.questions, state.filled, left, null));
        }
        Locator named = page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(SUBMIT))
                .filter(new Locator.FilterOptions().setVisible(true));
        Locator own = page.locator("form").filter(new Locator.FilterOptions().setHas(page.locator("[data-jaq]")))
                .locator("button[type=submit], input[type=submit]").filter(new Locator.FilterOptions().setVisible(true));
        Locator button = named.count() > 0 ? named.first() : own.count() == 1 ? own : null;
        if (missing || left || button == null) { // something only you can finish
            return Optional.of(new FillResult(state.questions, state.filled, left, SubmitResult.needsPerson()));
        }
        beforeSubmit.run();
        Page form = page;
        SubmitResult sent = SubmitButton.press(page, button, () -> confirmed(form), true, 45_000,
                "no confirmation seen: the form may have errors");
        if (sent.ok()) {
            PageTools.screenshot(page, request.shotDir().resolve("confirmation.png"));
        }
        return Optional.of(new FillResult(state.questions, state.filled, left, sent));
    }

    @Override
    public GuidedResult guide(Page start, FormRequest request, boolean goToForm, long waitMs) {
        long end = System.currentTimeMillis() + waitMs;
        FormState state = new FormState();
        int step = 0;
        boolean signingIn = false;
        String say = "Click Apply on this page if you need to. We fill in the form when it appears.";
        Page page = start;
        if (goToForm) { // the form was found out of sight: open it for you
            try {
                Page found = toForm(start, 8000);
                page = found == null ? start : found;
            } catch (RuntimeException e) {
                log.info("could not reach the form: {}", e.getMessage());
            }
        }
        while (System.currentTimeMillis() < end && !page.isClosed()) {
            try {
                refuseBlocked(page);
                // No form seen yet means nothing can have been submitted.
                String proof = step > 0 ? confirmed(page) : null;
                if (proof != null) {
                    PageTools.screenshot(page, request.shotDir().resolve("confirmation.png"));
                    PageTools.notice(page, "Application sent, thank you. This window will now close by itself.", 6000);
                    return new GuidedResult(true, proof, state.questions, state.filled, step);
                }
                Map<String, Object> read = step < MAX_STEPS ? readFields(page, "s" + step + "_") : Map.of("fields", List.of());
                boolean login = is(read, "login");
                if (login) {
                    signingIn = true;
                    say = "Please sign in or create your account here. We take over once you are in.";
                } else if (signingIn) {
                    signingIn = false;
                    say = "Signed in, thank you. We fill in the form from here. You press Next and Submit.";
                }
                PageTools.notice(page, say);
                if (!login && !fields(read).isEmpty()) {
                    step++;
                    PageTools.notice(page, (say.startsWith("Signed in") ? "Signed in, thank you. " : "") + "Filling in the form, please wait…");
                    fillFields(page, fields(read), state, request);
                    PageTools.screenshot(page, request.shotDir().resolve("step" + Math.min(step, MAX_STEPS) + ".png"));
                    say = "We filled in what we could. Please check it, complete anything empty, then press Next or Submit yourself.";
                    PageTools.notice(page, say);
                }
            } catch (BlockedSiteException e) {
                throw e;
            } catch (RuntimeException e) {
                log.info("guided: {}", e.getMessage()); // the page changed under us: look again
            }
            try {
                page.waitForTimeout(2000);
            } catch (RuntimeException e) {
                break; // you closed the window
            }
        }
        PageTools.notice(page, "Time is up, so this window will close. If you did not submit, apply again from the dashboard.", 6000);
        return new GuidedResult(false, null, state.questions, state.filled, step);
    }
}
