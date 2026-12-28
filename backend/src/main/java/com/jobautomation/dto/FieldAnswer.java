package com.jobautomation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/** The answer to one question, where it came from, and (after filling) whether the form took it. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FieldAnswer(String id, String answer, String source, String label, Boolean ok) {

    public FieldAnswer(String id, String answer, String source) {
        this(id, answer, source, null, null);
    }
}
