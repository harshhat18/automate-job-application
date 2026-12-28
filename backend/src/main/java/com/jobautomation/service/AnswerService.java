package com.jobautomation.service;

import java.util.List;

import com.jobautomation.dto.FieldAnswer;
import com.jobautomation.dto.Question;
import com.jobautomation.entity.Answer;

public interface AnswerService {

    List<Answer> all();

    Answer add(String pattern, String answer);

    void delete(Integer id);

    /** Saves an answer for this question, replacing an earlier one. */
    void remember(String question, String answer);

    /** A question you already answered word for word gets that answer, whatever the agent said. */
    List<FieldAnswer> applySaved(List<Question> questions, List<FieldAnswer> answers, List<Answer> bank);

    /** Required questions that still need you. */
    List<Question> unanswered(List<Question> questions, List<FieldAnswer> answers);
}
