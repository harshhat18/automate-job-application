package com.jobautomation.dto;

import java.util.List;

/** The tailored resume of one job, as the API shows it. */
public record TailoredView(Integer jobId, String latex, List<String> changes, List<String> gaps, boolean useTailored, boolean running) {
}
