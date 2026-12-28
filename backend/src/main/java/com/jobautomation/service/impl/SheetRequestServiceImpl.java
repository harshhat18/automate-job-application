package com.jobautomation.service.impl;

import java.util.List;

import com.jobautomation.enums.TaskStatus;
import com.jobautomation.repository.TaskRepository;
import com.jobautomation.service.SheetRequestService;
import com.jobautomation.service.TaskQueueService;

import org.springframework.stereotype.Service;

@Service
public class SheetRequestServiceImpl implements SheetRequestService {

    private final TaskRepository tasks;
    private final TaskQueueService queue;

    SheetRequestServiceImpl(TaskRepository tasks, TaskQueueService queue) {
        this.tasks = tasks;
        this.queue = queue;
    }

    @Override
    public boolean requestSync() {
        if (tasks.existsByTypeAndStatusIn("sheet_sync", List.of(TaskStatus.QUEUED, TaskStatus.RUNNING))) {
            return false;
        }
        queue.enqueue("sheet_sync", null);
        return true;
    }
}
