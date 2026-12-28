package com.jobautomation.dto;

import java.util.List;

/** What to look for. Sources add to problems instead of failing the whole search. */
public record SearchCriteria(List<Query> queries, JobFilter filter, List<String> problems) {
}
