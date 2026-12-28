package com.jobautomation.dto;

import java.util.List;

/** A company form filled out of sight. Sent is null when it was not submitted. Left means choices only you can make. */
public record FillResult(List<Question> questions, List<FieldAnswer> filled, boolean left, SubmitResult sent) {
}
