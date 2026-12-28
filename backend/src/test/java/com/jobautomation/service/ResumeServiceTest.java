package com.jobautomation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.nio.file.Path;

import com.jobautomation.entity.Application;
import com.jobautomation.entity.Job;
import com.jobautomation.enums.JobStatus;
import com.jobautomation.repository.ApplicationRepository;
import com.jobautomation.repository.JobRepository;
import com.jobautomation.repository.TailoredResumeRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** The AI and the LaTeX compiler are faked. */
@SpringBootTest(properties = "app.data-dir=target/resume-test")
class ResumeServiceTest {

    static final String MASTER = "\\documentclass{article}\n\\usepackage{enumitem}\n\\begin{document}\nJava developer, 3 years.\n\\end{document}";

    @Autowired ResumeService resumes;
    @Autowired ResumeFileService files;
    @Autowired JobRepository jobs;
    @Autowired ApplicationRepository applications;
    @Autowired TailoredResumeRepository tailored;
    @Autowired SettingsService settings;
    @MockitoBean ClaudeService claude;
    @MockitoBean LatexService latex;

    Integer job;

    @BeforeEach
    void start() {
        tailored.deleteAll();
        applications.deleteAll();
        jobs.deleteAll();
        Job saved = Job.pasted("https://example.com/job", "example");
        saved.describe("Java Developer", "We need Java and 5 years.");
        job = jobs.save(saved).getId();
        when(latex.pdf(anyString())).thenReturn("%PDF made up".getBytes());
        settings.set("resume_latex", MASTER);
    }

    private static String reply(String body) {
        return "```latex\n\\documentclass{book}\n\\begin{document}\n" + body + "\n\\end{document}\n```\n"
                + "```json\n{\"changes\":[\"reworded\"],\"gaps\":[\"5 years\"]}\n```";
    }

    private void agentWrites(String... bodies) {
        var stub = when(claude.ask(eq("resume"), anyString())).thenReturn(reply(bodies[0]));
        for (int i = 1; i < bodies.length; i++) {
            stub = stub.thenReturn(reply(bodies[i]));
        }
    }

    @Test
    void isNotAttachedUntilYouChooseIt() {
        agentWrites("Developer (Java), 3 years.\\vspace{4pt}");
        resumes.tailor(job);

        assertThat(resumes.tailored(job).latex()).startsWith("\\documentclass{article}\n\\usepackage{enumitem}");
        assertThat(resumes.tailored(job).gaps()).containsExactly("5 years");
        assertThat(files.forApplication(job)).endsWithRaw(Path.of("resume", "resume.pdf"));
        resumes.choose(job, true);
        assertThat(files.forApplication(job)).endsWithRaw(Path.of("jobs", String.valueOf(job), "resume.pdf"));
        resumes.tailor(job); // written again: you choose again
        assertThat(resumes.tailored(job).useTailored()).isFalse();
    }

    @Test
    void refusesFileCommandsAndInventedNumbers() {
        agentWrites("\\input{../../.env}", "Java developer, 5 years.");
        assertThatThrownBy(() -> resumes.tailor(job)).hasMessageContaining("number 5");
        assertThat(tailored.findAll()).isEmpty();
        agentWrites("\\input{secret}", "\\usepackage{verbatim}");
        assertThatThrownBy(() -> resumes.tailor(job)).hasMessageContaining("not allowed");
    }

    @Test
    void keepsYourOwnIconButNoOtherPicture() {
        String icon = "\\includegraphics[height=0.3cm]{icon.png}";
        settings.set("resume_latex", MASTER.replace("Java developer", icon + " Java developer"));
        agentWrites(icon + " Java developer, 3 years.");
        resumes.tailor(job);
        assertThat(resumes.tailored(job).latex()).contains(icon);
        agentWrites("\\includegraphics[height=0.3cm]{../../secret.png}");
        assertThatThrownBy(() -> resumes.tailor(job)).hasMessageContaining("not allowed");
    }

    @Test
    void choosingNeedsATailoredResumeAndStopsOnceSending() {
        assertThatThrownBy(() -> resumes.choose(job, true)).hasMessageContaining("no tailored");
        agentWrites("Java developer, 3 years.");
        resumes.tailor(job);
        Application row = new Application(job);
        row.setStatus(JobStatus.APPROVED);
        applications.save(row);
        assertThatThrownBy(() -> resumes.choose(job, true)).hasMessageContaining("being sent");
    }
}
