package com.jobautomation.service.impl;

import java.util.List;

import com.jobautomation.enums.TaskStatus;
import com.jobautomation.repository.TaskRepository;
import com.jobautomation.service.ScoreRequestService;
import com.jobautomation.service.TaskQueueService;

import org.springframework.stereotype.Service;

@Service
public class ScoreRequestServiceImpl implements ScoreRequestService {

    private final TaskRepository tasks;
    private final TaskQueueService queue;

    ScoreRequestServiceImpl(TaskRepository tasks, TaskQueueService queue) {
        this.tasks = tasks;
        this.queue = queue;
    }

    @Override
    public boolean request() {
        if (tasks.existsByTypeAndStatusIn("score", List.of(TaskStatus.QUEUED, TaskStatus.RUNNING))) {
            return false;
        }
        queue.enqueue("score", null);
        return true;
    }
}
