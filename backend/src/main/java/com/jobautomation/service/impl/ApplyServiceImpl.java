package com.jobautomation.service.impl;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import com.jobautomation.adapter.FormAdapter;
import com.jobautomation.adapter.FormText;
import com.jobautomation.browser.BlockedSites;
import com.jobautomation.browser.BrowserSession;
import com.jobautomation.browser.PageTools;
import com.jobautomation.dto.AppSettings;
import com.jobautomation.dto.FieldAnswer;
import com.jobautomation.dto.FillResult;
import com.jobautomation.dto.FormRequest;
import com.jobautomation.dto.GuidedResult;
import com.jobautomation.dto.Profile;
import com.jobautomation.dto.Question;
import com.jobautomation.dto.SubmitResult;
import com.jobautomation.entity.Answer;
import com.jobautomation.entity.Application;
import com.jobautomation.entity.Job;
import com.jobautomation.enums.JobStatus;
import com.jobautomation.exception.BlockedSiteException;
import com.jobautomation.repository.ApplicationRepository;
import com.jobautomation.repository.JobRepository;
import com.jobautomation.service.AgentService;
import com.jobautomation.service.AnswerService;
import com.jobautomation.service.ApplyService;
import com.jobautomation.service.BrowserService;
import com.jobautomation.service.CompanySiteService;
import com.jobautomation.service.ProfileService;
import com.jobautomation.service.ResumeFileService;
import com.jobautomation.service.SettingsService;
import com.jobautomation.service.TaskQueueService;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitUntilState;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Service
public class ApplyServiceImpl implements ApplyService {

    private static final Logger log = LoggerFactory.getLogger(ApplyServiceImpl.class);
    private static final String UNSURE = "It may or may not have been sent: check your email before you try again.";

    private final JobRepository jobs;
    private final ApplicationRepository applications;
    private final AgentService agent;
    private final AnswerService answerBank;
    private final SettingsService settings;
    private final ProfileService profiles;
    private final BrowserService browser;
    private final CompanySiteService companySites;
    private final ResumeFileService resumes;
    private final List<FormAdapter> adapters;
    private final TransactionTemplate transaction;
    private final JsonMapper json;
    private final TaskQueueService queue;
    private final Path dataDir;
    private final long guidedWaitMs;

    ApplyServiceImpl(JobRepository jobs, ApplicationRepository applications, AgentService agent, AnswerService answerBank,
            SettingsService settings, ProfileService profiles, BrowserService browser, CompanySiteService companySites,
            ResumeFileService resumes, List<FormAdapter> adapters, TransactionTemplate transaction, JsonMapper json,
            @Lazy TaskQueueService queue, // lazy: the queue holds the handlers, which use this service
            @Value("${app.data-dir}") String dataDir, @Value("${app.browser.guided-wait-minutes}") long guidedWaitMinutes) {
        this.jobs = jobs;
        this.applications = applications;
        this.agent = agent;
        this.answerBank = answerBank;
        this.settings = settings;
        this.profiles = profiles;
        this.browser = browser;
        this.companySites = companySites;
        this.resumes = resumes;
        this.adapters = adapters;
        this.transaction = transaction;
        this.json = json;
        this.queue = queue;
        this.dataDir = Path.of(dataDir).toAbsolutePath().normalize();
        this.guidedWaitMs = guidedWaitMinutes * 60_000;
    }

    @Override
    public void run(Integer jobId, boolean approved) {
        try {
            apply(jobId, approved);
        } catch (BlockedSiteException e) {
            record(job(jobId), JobStatus.MANUAL_APPLY, null, null, null, e.getMessage());
        } catch (RuntimeException e) {
            // Anything that breaks after Submit may have been pressed is recorded, never retried: it could send twice.
            if (!approved && status(jobId) != JobStatus.SUBMITTING) {
                throw e;
            }
            String message = String.valueOf(e.getMessage());
            record(job(jobId), JobStatus.FAILED, null, null, null,
                    message.substring(0, Math.min(message.length(), 300)) + ". " + UNSURE);
        }
    }

    private void apply(Integer jobId, boolean approved) {
        Job job = job(jobId);
        Application stored = applications.findByJobId(jobId).orElse(null);
        JobStatus before = stored == null ? null : stored.getStatus();

        // Never apply twice: the same posting may be saved under another row.
        boolean twin = jobs.existsByApplyUrlAndStatusAndIdNot(job.getApplyUrl(), JobStatus.APPLIED, jobId);
        if (job.getStatus() == JobStatus.APPLIED || before == JobStatus.APPLIED || twin) {
            if (job.getStatus() != JobStatus.APPLIED) {
                record(job, JobStatus.DUPLICATE, null, null, null, "already applied: not applying again");
            }
            return;
        }
        if (before == JobStatus.SUBMITTING) { // a run that was cut off is never repeated by itself
            record(job, JobStatus.FAILED, null, null, null, "the app stopped while sending. " + UNSURE);
            return;
        }
        if (approved) { // only what you approved
            if (before != JobStatus.APPROVED) {
                return;
            }
            record(job, JobStatus.SUBMITTING, null, null, null, null);
        }
        AppSettings s = settings.appSettings();
        // Nothing is sent without your Submit, except in auto-submit mode with dry run off.
        boolean willSubmit = approved || ("auto".equals(s.reviewMode()) && !s.dryRun());
        // Past the daily limit, an automatic application waits for your review instead.
        if (willSubmit && !approved && applications.countByModeAndSubmittedAtStartingWith("auto",
                LocalDate.now(ZoneOffset.UTC).toString()) >= s.capAts()) {
            log.info("job {}: today's limit of {} automatic applications is reached", jobId, s.capAts());
            willSubmit = false;
        }

        boolean send = willSubmit;
        String url = job.getApplyUrl();
        if (url == null || url.isBlank()) {
            record(job, JobStatus.MANUAL_APPLY, null, null, null, "this job has no application link: apply by hand");
            return;
        }
        if (BlockedSites.matches(url)) {
            throw new BlockedSiteException();
        }
        Path resume = resumes.forApplication(jobId);
        if (!Files.isRegularFile(resume)) {
            record(job, JobStatus.MANUAL_APPLY, null, null, null, "no resume PDF found");
            return;
        }
        List<Question> oldQuestions = approved ? read(stored.getQuestionsJson(), new TypeReference<>() {
        }) : List.of();
        List<FieldAnswer> oldAnswers = approved ? read(stored.getAnswersJson(), new TypeReference<>() {
        }) : List.of();

        FormAdapter adapter = adapters.stream().filter(a -> a.detects(url)).findFirst().orElse(null);
        if (adapter == null) {
            companySite(job, url, resume, send, approved, oldQuestions, oldAnswers);
        } else {
            knownSite(job, adapter, url, resume, send, approved, oldAnswers);
        }
    }

    private void knownSite(Job job, FormAdapter adapter, String url, Path resume, boolean willSubmit, boolean approved,
            List<FieldAnswer> reviewed) {
        Profile profile = profiles.profile();
        BrowserSession session = browser.open(false); // a window opens only for a CAPTCHA
        String bye = "Something went wrong. The dashboard shows what happened.";
        try {
            Page page = session.page();
            open(page, adapter.formUrl(url));
            learnPasted(page, job);
            List<Question> questions = adapter.readQuestions(page, profile);
            List<FieldAnswer> answers = approved ? reviewed : agent.answer(job, questions);

            List<Question> openQuestions = answerBank.unanswered(questions, answers);
            if (!openQuestions.isEmpty()) {
                record(job, JobStatus.NEEDS_INPUT, questions, answers, null, needs(openQuestions));
                return;
            }
            List<String> failed = adapter.fill(page, profile, resume, questions, answers);
            Path shot = shotDir(job).resolve("apply.png");
            PageTools.screenshot(page, shot);
            if (!failed.isEmpty()) {
                record(job, JobStatus.NEEDS_INPUT, questions, answers, shot, "could not fill: " + String.join(", ", failed));
                return;
            }
            if (!willSubmit) {
                record(job, JobStatus.AWAITING_REVIEW, questions, answers, shot, null);
                return;
            }
            record(job, JobStatus.SUBMITTING, questions, answers, shot, null);
            SubmitResult result = adapter.submit(page, true);
            if (result.human()) { // nothing was sent yet: do it again in a window, where you can solve the CAPTCHA
                session.close();
                session = browser.open(true);
                page = session.page();
                open(page, adapter.formUrl(url));
                adapter.readQuestions(page, profile); // waits until the form is ready
                PageTools.notice(page, "This site asks for a CAPTCHA. Filling in the form again, please wait.");
                failed = adapter.fill(page, profile, resume, questions, answers);
                if (!failed.isEmpty()) {
                    bye = "We could not fill every field. Please go to the dashboard.";
                    record(job, JobStatus.NEEDS_INPUT, questions, answers, shot, "could not fill: " + String.join(", ", failed));
                    return;
                }
                PageTools.notice(page, "Please solve the CAPTCHA. We submit the application for you.");
                result = adapter.submit(page, false);
            }
            if (result.ok()) {
                PageTools.screenshot(page, shotDir(job).resolve("confirmation.png"));
                bye = "Application sent, thank you.";
                record(job, JobStatus.APPLIED, questions, answers, shot, "confirmation seen: \"" + result.proof() + "\"");
            } else {
                bye = "We did not see a confirmation. The dashboard shows what happened.";
                record(job, JobStatus.FAILED, questions, answers, shot, result.message() + ". " + UNSURE);
            }
        } finally {
            if (session.visible()) {
                PageTools.notice(session.page(), bye + " This window will now close by itself.", 5000);
            }
            session.close();
        }
    }

    /**
     * No adapter for this site. First try it out of sight. Only if the site needs you does it open in your own
     * signed-in window, where the plain fields are filled while you click through.
     */
    private void companySite(Job job, String url, Path resume, boolean willSubmit, boolean approved,
            List<Question> oldQuestions, List<FieldAnswer> oldAnswers) {
        // Answers you already approved are used as they are; only new questions go to the agent.
        List<Answer> approvedAnswers = new ArrayList<>();
        for (Question q : oldQuestions) {
            oldAnswers.stream().filter(a -> a.id().equals(q.id()) && !FormText.missing(a.answer())).findFirst()
                    .ifPresent(a -> approvedAnswers.add(new Answer(q.label(), a.answer())));
        }
        FormRequest request = new FormRequest(profiles.profile(), resume, shotDir(job), questions -> {
            List<FieldAnswer> have = answerBank.applySaved(questions, List.of(), approvedAnswers);
            List<Question> rest = questions.stream().filter(q -> have.stream().noneMatch(a -> a.id().equals(q.id()))).toList();
            List<FieldAnswer> all = new ArrayList<>(have);
            if (!rest.isEmpty()) {
                all.addAll(agent.answer(job, rest));
            }
            return all;
        });

        boolean reviewed = approved;
        FillResult hidden = null;
        try (BrowserSession session = browser.open(false)) {
            Runnable beforeSubmit = willSubmit ? () -> record(job, JobStatus.SUBMITTING, null, null, null, null) : null;
            hidden = companySites.fillHidden(session.page(), url, request, page -> learnPasted(page, job), beforeSubmit).orElse(null);
        } catch (BlockedSiteException e) {
            throw e;
        } catch (RuntimeException e) {
            if (status(job.getId()) == JobStatus.SUBMITTING) {
                throw e; // Submit may have been pressed: record it as failed, never go on to a window
            }
            log.info("could not fill out of sight, opening a window: {}", e.getMessage());
        }
        if (hidden != null) {
            Path shot = shotDir(job).resolve("apply.png");
            List<Question> open = answerBank.unanswered(hidden.questions(), hidden.filled());
            if (!open.isEmpty()) {
                record(job, JobStatus.NEEDS_INPUT, hidden.questions(), hidden.filled(), shot, needs(open));
                return;
            }
            if (!willSubmit) {
                record(job, JobStatus.AWAITING_REVIEW, hidden.questions(), hidden.filled(), shot, hidden.left()
                        ? "form filled, not submitted. A window will open when you submit, because the site has choices only you can make"
                        : null);
                return;
            }
            SubmitResult sent = hidden.sent();
            if (sent.ok()) {
                record(job, JobStatus.APPLIED, hidden.questions(), hidden.filled(), shot, "confirmation seen: \"" + sent.proof() + "\"");
                return;
            }
            if (!sent.human()) {
                record(job, JobStatus.FAILED, hidden.questions(), hidden.filled(), shot, sent.message() + ". " + UNSURE);
                return;
            }
            reviewed = true; // the form is there: the window can go straight to it
        }
        try (BrowserSession session = browser.openSignedIn()) {
            Page page = session.page();
            open(page, url);
            learnPasted(page, job);
            GuidedResult out = companySites.guide(page, request, reviewed, guidedWaitMs);
            Path shot = out.steps() > 0 ? shotDir(job).resolve("step" + Math.min(out.steps(), 8) + ".png") : null;
            String bad = out.filled().stream().filter(x -> !Boolean.TRUE.equals(x.ok())).map(FieldAnswer::label)
                    .collect(Collectors.joining("; "));
            if (out.applied()) {
                String note = "confirmation seen: \"" + out.proof() + "\"" + (bad.isEmpty() ? "" : ", but these fields were not filled by the app: " + bad);
                record(job, JobStatus.APPLIED, out.questions(), out.filled(), shot, note);
            } else {
                record(job, JobStatus.MANUAL_APPLY, out.questions(), out.filled(), shot,
                        "filled what I could, but did not see a confirmation. If you submitted it, nothing more to do; if not, finish it by hand");
            }
        }
    }

    private static void open(Page page, String url) {
        page.navigate(url, new Page.NavigateOptions().setWaitUntil(WaitUntilState.DOMCONTENTLOADED).setTimeout(60_000));
    }

    // A pasted link has no details yet: read them from the page we just opened.
    private void learnPasted(Page page, Job job) {
        if (!"manual".equals(job.getSource()) || !"Pasted job link".equals(job.getTitle())) {
            return;
        }
        String title = "";
        String text = "";
        try {
            title = page.title().strip();
            text = page.innerText("body");
        } catch (RuntimeException e) {
            log.info("could not read the job page: {}", e.getMessage());
        }
        job.describe(title.isEmpty() ? job.getTitle() : title.substring(0, Math.min(title.length(), 120)),
                text.substring(0, Math.min(text.length(), 4000)));
        transaction.executeWithoutResult(t -> jobs.findById(job.getId()).orElseThrow()
                .describe(job.getTitle(), job.getDescription()));
    }

    /** Saves how an application stands. A null value keeps what was there. */
    private void record(Job job, JobStatus status, List<Question> questions, List<FieldAnswer> answers, Path shot, String error) {
        String mode = settings.appSettings().reviewMode();
        transaction.executeWithoutResult(t -> {
            Application a = applications.findByJobId(job.getId()).orElseGet(() -> new Application(job.getId()));
            a.setMode(mode);
            a.setStatus(status);
            a.setError(error == null ? null : error.substring(0, Math.min(error.length(), 500)));
            if (questions != null) {
                a.setQuestionsJson(json.writeValueAsString(questions));
            }
            if (answers != null) {
                a.setAnswersJson(json.writeValueAsString(answers));
            }
            if (shot != null) {
                a.setScreenshot(dataDir.relativize(shot.toAbsolutePath().normalize()).toString().replace('\\', '/'));
            }
            if (status == JobStatus.APPLIED) {
                a.setSubmittedAt(Instant.now().truncatedTo(ChronoUnit.SECONDS).toString());
            }
            applications.save(a);
            jobs.findById(job.getId()).orElseThrow().setStatus(status);
        });
        job.setStatus(status);
        log.info("job {} ({}) -> {}", job.getId(), job.getCompany(), status); // no error text: it can quote your answers
        if (job.getSheetRow() != null && status != JobStatus.SUBMITTING) {
            queue.enqueue("sheet_report", job.getId()); // its own task, so a sheet problem never fails an application
        }
    }

    private Job job(Integer jobId) {
        return jobs.findById(jobId).orElseThrow(() -> new IllegalStateException("job " + jobId + " not found"));
    }

    private JobStatus status(Integer jobId) {
        return applications.findByJobId(jobId).map(Application::getStatus).orElse(null);
    }

    private Path shotDir(Job job) {
        try {
            return Files.createDirectories(dataDir.resolve("jobs/" + job.getId()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String needs(List<Question> open) {
        return "needs your answer: " + open.stream().map(Question::label).collect(Collectors.joining("; "));
    }

    private <T> List<T> read(String text, TypeReference<List<T>> type) {
        return text == null ? List.of() : json.readValue(text, type);
    }
}
