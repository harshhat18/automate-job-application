package com.jobautomation.dto;

import java.util.List;

/** A resume the agent wrote, with its PDF already compiled. */
public record ResumeDraft(String latex, byte[] pdf, List<String> changes, List<String> gaps) {
}
