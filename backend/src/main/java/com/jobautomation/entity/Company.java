package com.jobautomation.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A company job board that is checked on every search. */
@Entity
@Table(name = "companies")
public class Company {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private String name;
    private String ats;
    private String slug;
    private Integer active = 1;

    protected Company() {
    }

    public Company(String ats, String slug, String name) {
        this.ats = ats;
        this.slug = slug;
        this.name = name;
    }

    public void setActive(boolean on) { this.active = on ? 1 : 0; }

    public Integer getId() { return id; }
    public String getName() { return name; }
    public String getAts() { return ats; }
    public String getSlug() { return slug; }
    public boolean isActive() { return active != null && active == 1; }
}
