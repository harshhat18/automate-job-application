package com.jobautomation.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/** How many calls were made to one source on one day. */
@Entity
@Table(name = "api_usage")
@IdClass(ApiUsageId.class)
public class ApiUsage {

    @Id
    private String source;
    @Id
    private String date;
    private int calls;

    protected ApiUsage() {
    }

    public ApiUsage(String source, String date) {
        this.source = source;
        this.date = date;
    }

    public int getCalls() { return calls; }
    public void add() { calls++; }
}
