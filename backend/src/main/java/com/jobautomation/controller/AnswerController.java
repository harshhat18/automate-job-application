package com.jobautomation.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.jobautomation.entity.Answer;
import com.jobautomation.service.AnswerService;

@RestController
@RequestMapping("/api/answers")
public class AnswerController {

    private final AnswerService answers;

    AnswerController(AnswerService answers) {
        this.answers = answers;
    }


    @GetMapping
    List<Answer> all() {
        return answers.all();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Answer add(@Valid @RequestBody Answer body) {
        return answers.add(body.getPattern(), body.getAnswer());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Integer id) {
        answers.delete(id);
    }
}
