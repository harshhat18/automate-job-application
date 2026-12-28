package com.jobautomation.service.impl;

import java.util.List;

import com.jobautomation.enums.TaskStatus;
import com.jobautomation.repository.TaskRepository;
import com.jobautomation.service.SearchRequestService;
import com.jobautomation.service.TaskQueueService;

import org.springframework.stereotype.Service;

@Service
public class SearchRequestServiceImpl implements SearchRequestService {

    private final TaskRepository tasks;
    private final TaskQueueService queue;

    SearchRequestServiceImpl(TaskRepository tasks, TaskQueueService queue) {
        this.tasks = tasks;
        this.queue = queue;
    }

    @Override
    public boolean request() {
        if (tasks.existsByTypeAndStatusIn("search", List.of(TaskStatus.QUEUED, TaskStatus.RUNNING))) {
            return false;
        }
        queue.enqueue("search", null);
        return true;
    }
}
