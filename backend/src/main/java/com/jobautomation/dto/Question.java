package com.jobautomation.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * A question on an application form. Type is text, textarea, select, checkbox or unsupported.
 * Lookup marks a search box where a listed value must be picked.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Question(String id, String label, boolean required, String type, List<String> options, Boolean lookup) {

    public Question(String id, String label, boolean required, String type, List<String> options) {
        this(id, label, required, type, options, null);
    }

    public List<String> options() {
        return options == null ? List.of() : options;
    }
}
