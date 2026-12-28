package com.jobautomation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** The resume written for one job. */
@Entity
@Table(name = "tailored")
public class TailoredResume {

    @Id
    @Column(name = "job_id")
    private Integer jobId;

    @Column(name = "resume_latex")
    private String latex;

    @Column(name = "changes_json")
    private String changesJson;

    @Column(name = "gaps_json")
    private String gapsJson;

    @Column(name = "use_for_apply")
    private int useForApply; // 1 = attach this one instead of your original

    protected TailoredResume() {
    }

    public TailoredResume(Integer jobId) {
        this.jobId = jobId;
    }

    public String getLatex() { return latex; }
    public String getChangesJson() { return changesJson; }
    public String getGapsJson() { return gapsJson; }
    public boolean isUseForApply() { return useForApply == 1; }

    public void setLatex(String latex) { this.latex = latex; }
    public void setChangesJson(String json) { this.changesJson = json; }
    public void setGapsJson(String json) { this.gapsJson = json; }
    public void setUseForApply(boolean use) { this.useForApply = use ? 1 : 0; }
}
