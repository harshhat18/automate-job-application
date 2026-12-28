package com.jobautomation.dto;

/** A watched company. openJobs is only known right after it is added. */
public record CompanyView(Integer id, String name, String ats, String slug, boolean active, Integer openJobs) {
}
