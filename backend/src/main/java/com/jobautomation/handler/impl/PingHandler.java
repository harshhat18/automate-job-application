package com.jobautomation.handler.impl;

import org.springframework.stereotype.Component;

import com.jobautomation.entity.Task;
import com.jobautomation.handler.TaskHandler;

/** Does nothing. It is there to check that the queue works. */
@Component
public class PingHandler implements TaskHandler {

    @Override
    public String type() {
        return "ping";
    }

    @Override
    public void handle(Task task) {
    }
}
