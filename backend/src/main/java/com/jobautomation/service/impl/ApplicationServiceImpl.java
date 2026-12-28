package com.jobautomation.service.impl;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.jobautomation.dto.ApplicationView;
import com.jobautomation.dto.ApplyNowResult;
import com.jobautomation.dto.FieldAnswer;
import com.jobautomation.dto.Question;
import com.jobautomation.entity.Application;
import com.jobautomation.entity.Job;
import com.jobautomation.enums.JobStatus;
import com.jobautomation.enums.TaskStatus;
import com.jobautomation.repository.ApplicationRepository;
import com.jobautomation.repository.JobRepository;
import com.jobautomation.repository.TaskRepository;
import com.jobautomation.service.AnswerService;
import com.jobautomation.service.ApplicationService;
import com.jobautomation.service.TaskQueueService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
@Transactional
public class ApplicationServiceImpl implements ApplicationService {

    private static final Logger log = LoggerFactory.getLogger(ApplicationServiceImpl.class);

    private static final Pattern TRACKING = Pattern.compile("(utm_.*|gh_src|src|ref|source)", Pattern.CASE_INSENSITIVE);
    private static final Pattern NAME_IN_PATH = Pattern.compile("(job-boards|boards)\\.greenhouse\\.io|jobs\\.(lever\\.co|ashbyhq\\.com)", Pattern.CASE_INSENSITIVE);
    private static final List<String> APPLY_TASKS = List.of("apply_now", "apply_submit");
    private static final List<TaskStatus> WAITING = List.of(TaskStatus.QUEUED, TaskStatus.RUNNING);

    private final JobRepository jobs;
    private final ApplicationRepository applications;
    private final TaskRepository tasks;
    private final TaskQueueService queue;
    private final AnswerService answerBank;
    private final JsonMapper json;
    private final Path dataDir;

    ApplicationServiceImpl(JobRepository jobs, ApplicationRepository applications, TaskRepository tasks, TaskQueueService queue,
            AnswerService answerBank, JsonMapper json, @Value("${app.data-dir}") String dataDir) {
        this.jobs = jobs;
        this.applications = applications;
        this.tasks = tasks;
        this.queue = queue;
        this.answerBank = answerBank;
        this.json = json;
        this.dataDir = Path.of(dataDir).toAbsolutePath().normalize();
    }

    @Override
    public ApplyNowResult applyNow(String url) {
        String link = normalize(url);
        List<String> either = List.of(url.trim(), link);
        Job job = jobs.findFirstByApplyUrlInOrUrlInOrderById(either, either)
                .orElseGet(() -> jobs.save(Job.pasted(link, companyOf(link))));
        return queueApply(job);
    }

    @Override
    public ApplyNowResult applyNow(Integer jobId) {
        return queueApply(jobs.findById(jobId).orElseThrow(() -> new NoSuchElementException("job not found")));
    }

    private ApplyNowResult queueApply(Job job) {
        if (job.getStatus() == JobStatus.APPLIED
                || jobs.existsByApplyUrlAndStatusAndIdNot(job.getApplyUrl(), JobStatus.APPLIED, job.getId())) {
            return new ApplyNowResult(job.getId(), "applied");
        }
        if (waiting(job.getId())) {
            return new ApplyNowResult(job.getId(), "running");
        }
        queue.enqueue("apply_now", job.getId());
        log.info("job {} queued to apply", job.getId());
        job.setStatus(JobStatus.QUEUED);
        // The old application (if any) is replaced by the new run, so it can't be submitted meanwhile.
        applications.findByJobId(job.getId()).ifPresent(a -> a.setStatus(JobStatus.QUEUED));
        return new ApplyNowResult(job.getId(), "queued");
    }

    private boolean waiting(Integer jobId) {
        return tasks.existsByJobIdAndTypeInAndStatusIn(jobId, APPLY_TASKS, WAITING);
    }

    @Override
    public boolean submit(Integer jobId, Map<String, String> edits) {
        Application application = inStatus(jobId, JobStatus.AWAITING_REVIEW);
        if (application == null) {
            return false;
        }
        List<FieldAnswer> answers = new ArrayList<>(answers(application));
        for (Question q : questions(application)) {
            String value = edits.get(q.id());
            if (value == null || ("select".equals(q.type()) && !q.options().contains(value.trim()))) {
                continue;
            }
            String typed = value.trim();
            Optional<FieldAnswer> old = answers.stream().filter(a -> a.id().equals(q.id())).findFirst();
            if (old.isPresent() ? !typed.equals(old.get().answer()) : !typed.isEmpty()) {
                answers.removeIf(a -> a.id().equals(q.id()));
                answers.add(new FieldAnswer(q.id(), typed, "user"));
            }
        }
        application.setAnswersJson(json.writeValueAsString(answers));
        setStatus(application, JobStatus.APPROVED);
        log.info("job {} approved by you", jobId);
        if (!waiting(jobId)) {
            queue.enqueue("apply_submit", jobId);
        }
        return true;
    }

    @Override
    public boolean cancel(Integer jobId) {
        Application application = inStatus(jobId, JobStatus.AWAITING_REVIEW, JobStatus.NEEDS_INPUT);
        if (application == null) {
            return false;
        }
        application.setError("you cancelled this application");
        setStatus(application, JobStatus.REJECTED);
        log.info("job {} cancelled by you", jobId);
        if (jobs.findById(jobId).orElseThrow().getSheetRow() != null) {
            queue.enqueue("sheet_report", jobId);
        }
        return true;
    }

    @Override
    public boolean answer(Integer jobId, Map<String, String> values) {
        Application application = inStatus(jobId, JobStatus.NEEDS_INPUT);
        if (application == null) {
            return false;
        }
        boolean complete = true;
        for (Question q : answerBank.unanswered(questions(application), answers(application))) {
            String value = values.getOrDefault(q.id(), "").trim();
            if (value.isEmpty() || "unsupported".equals(q.type()) || ("select".equals(q.type()) && !q.options().contains(value))) {
                complete = false;
                continue;
            }
            answerBank.remember(q.label(), value);
        }
        if (complete) {
            queueApply(jobs.findById(jobId).orElseThrow());
        }
        return complete;
    }

    private Application inStatus(Integer jobId, JobStatus... allowed) {
        return applications.findByJobId(jobId).filter(a -> Arrays.asList(allowed).contains(a.getStatus())).orElse(null);
    }

    private void setStatus(Application application, JobStatus status) {
        application.setStatus(status);
        jobs.findById(application.getJobId()).orElseThrow().setStatus(status);
    }

    private List<Question> questions(Application a) {
        return a.getQuestionsJson() == null ? List.of() : json.readValue(a.getQuestionsJson(), new TypeReference<>() {
        });
    }

    private List<FieldAnswer> answers(Application a) {
        return a.getAnswersJson() == null ? List.of() : json.readValue(a.getAnswersJson(), new TypeReference<>() {
        });
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationView> list() {
        Map<Integer, Job> byId = jobs.findAllById(applications.findAll().stream().map(Application::getJobId).toList())
                .stream().collect(Collectors.toMap(Job::getId, j -> j));
        return applications.findAllByOrderByIdDesc().stream()
                .filter(a -> byId.containsKey(a.getJobId()))
                .map(a -> view(a, byId.get(a.getJobId())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ApplicationView> find(Integer jobId) {
        return applications.findByJobId(jobId).map(a -> view(a, jobs.findById(jobId).orElseThrow()));
    }

    private ApplicationView view(Application a, Job job) {
        return new ApplicationView(job.getId(), job.getCompany(), job.getTitle(), job.getApplyUrl(), a.getStatus(), a.getError(),
                a.getSubmittedAt(), a.getScreenshot() != null, questions(a), answers(a));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Path> screenshot(Integer jobId) {
        return applications.findByJobId(jobId).map(Application::getScreenshot)
                // Rows copied from the first version start with "data/".
                .map(stored -> dataDir.resolve(stored.replaceFirst("^data/", "")).normalize())
                .filter(file -> file.startsWith(dataDir) && Files.isRegularFile(file));
    }

    private static final List<String> PICTURES = List.of("apply", "confirmation", "step1", "step2", "step3", "step4",
            "step5", "step6", "step7", "step8");

    @Override
    public List<String> screenshotNames(Integer jobId) {
        return PICTURES.stream().filter(name -> screenshot(jobId, name).isPresent()).toList();
    }

    @Override
    public Optional<Path> screenshot(Integer jobId, String name) {
        // Only the known names, so the request can't point at another file.
        return Optional.of(name).filter(PICTURES::contains)
                .map(n -> dataDir.resolve("jobs/" + jobId + "/" + n + ".png"))
                .filter(Files::isRegularFile);
    }

    /** A web link without tracking parameters, so pasting the same job twice makes one job. */
    static String normalize(String raw) {
        String bad = "That does not look like a web link. Paste the full job link, starting with https://";
        try {
            URI u = new URI(raw.trim());
            if (u.getScheme() == null || !u.getScheme().matches("(?i)https?") || u.getRawAuthority() == null) {
                throw new IllegalArgumentException(bad);
            }
            String query = u.getRawQuery() == null ? "" : Arrays.stream(u.getRawQuery().split("&"))
                    .filter(p -> !TRACKING.matcher(p.split("=", 2)[0]).matches())
                    .collect(Collectors.joining("&"));
            String out = u.getScheme() + "://" + u.getRawAuthority() + u.getRawPath() + (query.isEmpty() ? "" : "?" + query);
            return out.replaceFirst("/$", "");
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException(bad);
        }
    }

    private static String companyOf(String link) {
        URI u = URI.create(link);
        String[] path = u.getPath().split("/");
        if (NAME_IN_PATH.matcher(u.getHost()).matches() && path.length > 1) {
            return path[1];
        }
        return u.getHost().replaceFirst("^(www|jobs|careers|boards)\\.", "").split("\\.")[0];
    }
}
