package com.jobautomation.handler.impl;

import com.jobautomation.entity.Task;
import com.jobautomation.handler.TaskHandler;
import com.jobautomation.service.ApplyService;

import org.springframework.stereotype.Component;

@Component
public class ApplyNowHandler implements TaskHandler {

    private final ApplyService apply;

    ApplyNowHandler(ApplyService apply) {
        this.apply = apply;
    }

    @Override
    public String type() {
        return "apply_now";
    }

    @Override
    public void handle(Task task) {
        apply.run(task.getJobId(), false);
    }
}
