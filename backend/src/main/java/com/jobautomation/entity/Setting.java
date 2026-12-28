package com.jobautomation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A name and a value: settings, profile and master resume. */
@Entity
@Table(name = "kv")
public class Setting {

    @Id
    @Column(name = "key")
    private String key;

    private String value;

    protected Setting() {
    }

    public Setting(String key, String value) {
        this.key = key;
        this.value = value;
    }

    public String getValue() {
        return value;
    }
}
