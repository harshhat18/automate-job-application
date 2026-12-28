package com.jobautomation.dto;

/** How well one job fits your resume, and why. */
public record Fit(int score, String reason) {
}
