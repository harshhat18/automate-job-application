package com.jobautomation.dto;

/** Either a job link from the company, or the site and board name by hand. */
public record CompanyRequest(String link, String ats, String slug, String name) {
}
