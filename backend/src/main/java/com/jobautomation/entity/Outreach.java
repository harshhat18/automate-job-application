package com.jobautomation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One drafted message to one person. The app never sends it. */
@Entity
@Table(name = "outreach")
public class Outreach {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "job_id")
    private Integer jobId;

    private String person;
    private String email;
    private String mode;

    @Column(name = "draft_json")
    private String draftJson;

    protected Outreach() {
    }

    public Outreach(Integer jobId, String person, String email, String draftJson) {
        this.jobId = jobId;
        this.person = person;
        this.email = email;
        this.mode = "first";
        this.draftJson = draftJson;
    }

    public String getPerson() { return person; }
    public String getEmail() { return email; }
    public String getDraftJson() { return draftJson; }
}
