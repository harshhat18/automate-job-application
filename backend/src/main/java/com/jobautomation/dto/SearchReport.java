package com.jobautomation.dto;

import java.util.List;
import java.util.Map;

/** What the last search did. */
public record SearchReport(String finishedAt, Map<String, Integer> added, List<String> problems) {
}
