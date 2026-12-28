package com.jobautomation.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.jobautomation.entity.Task;
import com.jobautomation.service.TaskQueueService;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final TaskQueueService queue;

    TaskController(TaskQueueService queue) {
        this.queue = queue;
    }


    @GetMapping
    List<Task> latest() {
        return queue.latest();
    }

    @PostMapping("/ping")
    Task ping() {
        return queue.enqueue("ping", null);
    }
}
