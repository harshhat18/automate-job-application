package com.jobautomation.entity;

import java.util.Arrays;
import java.util.stream.Collectors;

import com.jobautomation.converter.JobStatusConverter;
import com.jobautomation.dto.FoundJob;
import com.jobautomation.enums.JobStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "jobs")
public class Job {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "dedupe_key")
    private String dedupeKey;

    private String source;
    private String company;
    private String title;
    private String location;
    private String url;

    @Column(name = "apply_url")
    private String applyUrl;

    private String ats;
    private String description;
    private Integer score;

    @Column(name = "fit_reason")
    private String fitReason;

    @Convert(converter = JobStatusConverter.class)
    private JobStatus status = JobStatus.FOUND;

    @Column(name = "sheet_row")
    private Integer sheetRow;

    protected Job() {
    }

    /** A job known only by a link you pasted. */
    public static Job pasted(String link, String company) {
        Job job = new Job();
        job.dedupeKey = "url:" + link;
        job.source = "manual";
        job.company = company;
        job.title = "Pasted job link";
        job.url = link;
        job.applyUrl = link;
        job.description = "";
        job.status = JobStatus.QUEUED;
        return job;
    }

    /** A row of your Google Sheet. */
    public static Job fromSheet(String key, String company, String title, String location, String link, String about, int row) {
        Job job = new Job();
        job.dedupeKey = key;
        job.source = "sheet";
        job.company = company;
        job.title = title;
        job.location = location;
        job.url = link;
        job.applyUrl = link;
        job.description = about;
        job.sheetRow = row;
        return job;
    }

    public static Job found(FoundJob f) {
        Job job = new Job();
        job.dedupeKey = dedupeKey(f.company(), f.title(), f.location());
        job.source = f.source();
        job.company = f.company();
        job.title = f.title();
        job.location = f.location();
        job.url = f.url();
        job.applyUrl = f.url();
        job.description = f.description().substring(0, Math.min(f.description().length(), 4000));
        return job;
    }

    /** The same job must always get the same key, so it is saved once. Same rule as the first version of the app. */
    public static String dedupeKey(String... parts) {
        return Arrays.stream(parts)
                .map(p -> p == null ? "" : p.toLowerCase().replaceAll("[^a-z0-9]+", " ").strip())
                .collect(Collectors.joining("|"));
    }

    /** Fills in the details of a pasted link, once its page has been opened. */
    public void describe(String title, String description) {
        this.title = title;
        this.description = description;
    }

    public Integer getId() { return id; }
    public Integer getSheetRow() { return sheetRow; }
    public String getSource() { return source; }
    public String getCompany() { return company; }
    public String getTitle() { return title; }
    public String getLocation() { return location; }
    public String getUrl() { return url; }
    public String getApplyUrl() { return applyUrl; }
    public String getDescription() { return description; }
    public Integer getScore() { return score; }
    public String getFitReason() { return fitReason; }
    public JobStatus getStatus() { return status; }
    /** A good score moves a newly found job to the shortlist. */
    public void score(int score, int threshold, String reason) {
        this.score = score;
        this.fitReason = reason;
        if (status == JobStatus.FOUND && score >= threshold) {
            status = JobStatus.SHORTLISTED;
        }
    }

    public void setStatus(JobStatus status) { this.status = status; }
}
