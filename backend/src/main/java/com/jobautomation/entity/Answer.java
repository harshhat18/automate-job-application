package com.jobautomation.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;

/** A question you have answered before, and your answer. */
@Entity
@Table(name = "answers")
public class Answer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @NotBlank
    private String pattern;

    @NotBlank
    private String answer;

    protected Answer() {
    }

    public Answer(String pattern, String answer) {
        this.pattern = pattern;
        this.answer = answer;
    }

    public Integer getId() { return id; }
    public String getPattern() { return pattern; }
    public String getAnswer() { return answer; }
}
