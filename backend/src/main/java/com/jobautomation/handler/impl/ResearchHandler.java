package com.jobautomation.handler.impl;

import com.jobautomation.entity.Task;
import com.jobautomation.handler.TaskHandler;
import com.jobautomation.service.ResearchService;

import org.springframework.stereotype.Component;

@Component
public class ResearchHandler implements TaskHandler {

    private final ResearchService research;

    ResearchHandler(ResearchService research) {
        this.research = research;
    }

    @Override
    public String type() {
        return "research";
    }

    @Override
    public void handle(Task task) {
        research.research(task.getJobId());
    }
}
