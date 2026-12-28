package com.jobautomation.handler.impl;

import com.jobautomation.entity.Task;
import com.jobautomation.handler.TaskHandler;
import com.jobautomation.service.ScoringService;

import org.springframework.stereotype.Component;

@Component
public class ScoreHandler implements TaskHandler {

    private final ScoringService scoring;

    ScoreHandler(ScoringService scoring) {
        this.scoring = scoring;
    }

    @Override
    public String type() {
        return "score";
    }

    @Override
    public void handle(Task task) {
        scoring.scoreNewJobs();
    }
}
