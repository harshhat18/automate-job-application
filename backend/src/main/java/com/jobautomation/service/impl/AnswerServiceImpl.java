package com.jobautomation.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.jobautomation.dto.FieldAnswer;
import com.jobautomation.dto.Question;
import com.jobautomation.entity.Answer;
import com.jobautomation.repository.AnswerRepository;
import com.jobautomation.service.AnswerService;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnswerServiceImpl implements AnswerService {

    private final AnswerRepository answers;

    AnswerServiceImpl(AnswerRepository answers) {
        this.answers = answers;
    }

    @Override
    public List<Answer> all() {
        return answers.findAll(Sort.by("id"));
    }

    @Override
    public Answer add(String pattern, String answer) {
        // A fresh object, so an id sent in the request can't overwrite a saved answer.
        return answers.save(new Answer(pattern.trim(), answer.trim()));
    }

    @Override
    public void delete(Integer id) {
        answers.deleteById(id);
    }

    @Override
    @Transactional
    public void remember(String question, String answer) {
        answers.deleteAll(answers.findByPattern(question));
        answers.save(new Answer(question, answer));
    }

    @Override
    public List<FieldAnswer> applySaved(List<Question> questions, List<FieldAnswer> given, List<Answer> bank) {
        List<FieldAnswer> out = new ArrayList<>(given);
        for (Question q : questions) {
            if (q.label() == null || same(q.label()).isEmpty()) {
                continue;
            }
            String saved = null;
            for (Answer a : bank) {
                if (same(a.getPattern()).equals(same(q.label()))) {
                    saved = a.getAnswer(); // the newest one wins
                }
            }
            // A dropdown only takes a real option.
            if (saved == null || ("select".equals(q.type()) && !q.options().contains(saved))) {
                continue;
            }
            out.removeIf(a -> a.id().equals(q.id()));
            out.add(new FieldAnswer(q.id(), saved, "answer_bank"));
        }
        return out;
    }

    @Override
    public List<Question> unanswered(List<Question> questions, List<FieldAnswer> given) {
        return questions.stream().filter(Question::required).filter(q -> given.stream()
                .filter(a -> a.id().equals(q.id()))
                .findFirst()
                .map(a -> "unknown".equals(a.source()) || a.answer() == null || a.answer().isEmpty() || "UNKNOWN".equals(a.answer()))
                .orElse(true))
                .toList();
    }

    private static String same(String text) {
        return text == null ? "" : text.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
