package com.jobautomation.entity;

import com.jobautomation.converter.JobStatusConverter;
import com.jobautomation.enums.JobStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One application: what was asked, what was answered, and how it ended. */
@Entity
@Table(name = "applications")
public class Application {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "job_id")
    private Integer jobId;

    private String mode;

    @Column(name = "questions_json")
    private String questionsJson;

    @Column(name = "answers_json")
    private String answersJson;

    private String screenshot;

    @Convert(converter = JobStatusConverter.class)
    private JobStatus status;

    private String error;

    @Column(name = "submitted_at")
    private String submittedAt;

    protected Application() {
    }

    public Application(Integer jobId) {
        this.jobId = jobId;
    }

    public Integer getJobId() { return jobId; }
    public String getMode() { return mode; }
    public String getQuestionsJson() { return questionsJson; }
    public String getAnswersJson() { return answersJson; }
    public String getScreenshot() { return screenshot; }
    public JobStatus getStatus() { return status; }
    public String getError() { return error; }
    public String getSubmittedAt() { return submittedAt; }

    public void setMode(String mode) { this.mode = mode; }
    public void setQuestionsJson(String json) { this.questionsJson = json; }
    public void setAnswersJson(String json) { this.answersJson = json; }
    public void setScreenshot(String screenshot) { this.screenshot = screenshot; }
    public void setStatus(JobStatus status) { this.status = status; }
    public void setError(String error) { this.error = error; }
    public void setSubmittedAt(String submittedAt) { this.submittedAt = submittedAt; }
}
