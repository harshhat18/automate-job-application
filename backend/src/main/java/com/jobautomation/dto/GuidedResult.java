package com.jobautomation.dto;

import java.util.List;

/** What happened in a window where you clicked through a company site. */
public record GuidedResult(boolean applied, String proof, List<Question> questions, List<FieldAnswer> filled, int steps) {
}
