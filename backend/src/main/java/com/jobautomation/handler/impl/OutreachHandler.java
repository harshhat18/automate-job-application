package com.jobautomation.handler.impl;

import com.jobautomation.entity.Task;
import com.jobautomation.handler.TaskHandler;
import com.jobautomation.service.ResearchService;

import org.springframework.stereotype.Component;

@Component
public class OutreachHandler implements TaskHandler {

    private final ResearchService research;

    OutreachHandler(ResearchService research) {
        this.research = research;
    }

    @Override
    public String type() {
        return "outreach";
    }

    @Override
    public void handle(Task task) {
        research.draft(task.getJobId());
    }
}
