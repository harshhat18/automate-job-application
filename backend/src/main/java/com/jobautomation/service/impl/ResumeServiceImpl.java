package com.jobautomation.service.impl;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.NoSuchElementException;

import com.jobautomation.dto.ResumeDraft;
import com.jobautomation.dto.TailoredView;
import com.jobautomation.entity.Application;
import com.jobautomation.entity.Job;
import com.jobautomation.entity.TailoredResume;
import com.jobautomation.enums.JobStatus;
import com.jobautomation.enums.TaskStatus;
import com.jobautomation.repository.ApplicationRepository;
import com.jobautomation.repository.JobRepository;
import com.jobautomation.repository.TailoredResumeRepository;
import com.jobautomation.repository.TaskRepository;
import com.jobautomation.service.LatexService;
import com.jobautomation.service.ResumeAgentService;
import com.jobautomation.service.ResumeFileService;
import com.jobautomation.service.ResumeService;
import com.jobautomation.service.SettingsService;

import org.springframework.stereotype.Service;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Agent and LaTeX runs take long, so no transaction is held around them: each save is its own. */
@Service
public class ResumeServiceImpl implements ResumeService {

    private static final Logger log = LoggerFactory.getLogger(ResumeServiceImpl.class);

    private final TailoredResumeRepository tailored;
    private final JobRepository jobs;
    private final ApplicationRepository applications;
    private final TaskRepository tasks;
    private final SettingsService settings;
    private final ResumeAgentService agent;
    private final LatexService latex;
    private final JsonMapper json;
    private final ResumeFileService files;

    ResumeServiceImpl(TailoredResumeRepository tailored, JobRepository jobs, ApplicationRepository applications,
            TaskRepository tasks, SettingsService settings, ResumeAgentService agent,
            LatexService latex, JsonMapper json, ResumeFileService files) {
        this.tailored = tailored;
        this.jobs = jobs;
        this.applications = applications;
        this.tasks = tasks;
        this.settings = settings;
        this.agent = agent;
        this.latex = latex;
        this.json = json;
        this.files = files;
    }

    @Override
    public String master() {
        return settings.get("resume_latex", "");
    }

    @Override
    public void saveMaster(String text) {
        latex.pdf(text);
        settings.set("resume_latex", text);
    }

    @Override
    public String convertMaster(boolean replace) {
        if (!replace && !master().isBlank()) {
            throw new IllegalArgumentException("you already have a LaTeX resume: pass replace=true to make it again");
        }
        String text = settings.get("resume_master", "");
        if (text.isBlank()) {
            throw new IllegalArgumentException("there is no resume text to convert: save it in the profile first");
        }
        String document = agent.convert(text);
        settings.set("resume_latex", document);
        return document;
    }

    @Override
    public byte[] masterPdf() {
        return latex.pdf(requireMaster());
    }

    @Override
    public void tailor(Integer jobId) {
        ResumeDraft draft = agent.tailor(job(jobId), requireMaster());
        notWhileSending(jobId);
        write(jobId, draft.pdf());
        TailoredResume row = tailored.findById(jobId).orElseGet(() -> new TailoredResume(jobId));
        row.setLatex(draft.latex());
        row.setChangesJson(json.writeValueAsString(draft.changes()));
        row.setGapsJson(json.writeValueAsString(draft.gaps()));
        row.setUseForApply(false); // you read it first
        tailored.save(row);
        log.info("job {}: tailored resume written", jobId);
    }

    @Override
    public TailoredView tailored(Integer jobId) {
        job(jobId);
        TailoredResume row = tailored.findById(jobId).orElseGet(() -> new TailoredResume(jobId));
        boolean running = tasks.existsByJobIdAndTypeInAndStatusIn(jobId, List.of("tailor_resume"),
                List.of(TaskStatus.QUEUED, TaskStatus.RUNNING));
        return new TailoredView(jobId, row.getLatex(), list(row.getChangesJson()), list(row.getGapsJson()), row.isUseForApply(), running);
    }

    @Override
    public void saveTailored(Integer jobId, String text) {
        job(jobId);
        notWhileSending(jobId);
        byte[] pdf = latex.pdf(text);
        TailoredResume row = tailored.findById(jobId).orElseGet(() -> new TailoredResume(jobId));
        write(jobId, pdf);
        row.setLatex(text);
        tailored.save(row);
    }

    @Override
    public byte[] tailoredPdf(Integer jobId) {
        if (tailored.findById(jobId).map(TailoredResume::getLatex).isEmpty()) {
            throw new NoSuchElementException("no tailored LaTeX resume for this job yet");
        }
        try {
            return Files.readAllBytes(files.tailoredPdf(jobId)); // exactly the file that would be attached
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void choose(Integer jobId, boolean useTailored) {
        job(jobId);
        notWhileSending(jobId);
        TailoredResume row = tailored.findById(jobId).orElse(null);
        if (row == null || row.getLatex() == null) {
            if (useTailored) {
                throw new IllegalArgumentException("there is no tailored LaTeX resume for this job yet");
            }
            return;
        }
        row.setUseForApply(useTailored);
        tailored.save(row);
    }

    private void write(Integer jobId, byte[] pdf) {
        try {
            Files.createDirectories(files.tailoredPdf(jobId).getParent());
            Files.write(files.tailoredPdf(jobId), pdf);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // What is being sent must not change under it.
    private void notWhileSending(Integer jobId) {
        JobStatus status = applications.findByJobId(jobId).map(Application::getStatus).orElse(null);
        if (status == JobStatus.APPROVED || status == JobStatus.SUBMITTING) {
            throw new IllegalArgumentException("this application is being sent: the resume can't change now");
        }
    }

    private String requireMaster() {
        String text = master();
        if (text.isBlank()) {
            throw new IllegalArgumentException("there is no LaTeX resume yet: convert or save one first");
        }
        return text;
    }

    private Job job(Integer jobId) {
        return jobs.findById(jobId).orElseThrow(() -> new NoSuchElementException("job " + jobId + " not found"));
    }

    private List<String> list(String text) {
        return text == null ? List.of() : json.readValue(text, new TypeReference<>() {
        });
    }
}
