package com.jobautomation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** The company note for one job. */
@Entity
@Table(name = "research")
public class Research {

    @Id
    @Column(name = "job_id")
    private Integer jobId;

    private String summary;
    private String domain;

    @Column(name = "people_json")
    private String peopleJson = "[]";

    protected Research() {
    }

    public Research(Integer jobId) {
        this.jobId = jobId;
    }

    public String getSummary() { return summary; }
    public String getDomain() { return domain; }
    public String getPeopleJson() { return peopleJson; }

    public void update(String summary, String domain, String peopleJson) {
        this.summary = summary;
        this.domain = domain;
        this.peopleJson = peopleJson;
    }
}
