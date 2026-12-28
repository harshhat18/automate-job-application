package com.jobautomation.handler.impl;

import com.jobautomation.entity.Task;
import com.jobautomation.handler.TaskHandler;
import com.jobautomation.service.ApplyService;

import org.springframework.stereotype.Component;

@Component
public class ApplySubmitHandler implements TaskHandler {

    private final ApplyService apply;

    ApplySubmitHandler(ApplyService apply) {
        this.apply = apply;
    }

    @Override
    public String type() {
        return "apply_submit";
    }

    @Override
    public void handle(Task task) {
        apply.run(task.getJobId(), true);
    }
}
