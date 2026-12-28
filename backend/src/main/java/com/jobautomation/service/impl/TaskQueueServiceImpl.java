package com.jobautomation.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.jobautomation.entity.Task;
import com.jobautomation.enums.TaskStatus;
import com.jobautomation.exception.QuotaExceededException;
import com.jobautomation.handler.TaskHandler;
import com.jobautomation.repository.TaskRepository;
import com.jobautomation.service.TaskQueueService;

@Service
public class TaskQueueServiceImpl implements TaskQueueService {

    static final int MAX_ATTEMPTS = 3;
    private static final Logger log = LoggerFactory.getLogger(TaskQueueServiceImpl.class);

    private final TaskRepository tasks;
    private final TransactionTemplate transaction;
    private final Map<String, TaskHandler> handlers;

    TaskQueueServiceImpl(TaskRepository tasks, TransactionTemplate transaction, List<TaskHandler> handlers) {
        this.tasks = tasks;
        this.transaction = transaction;
        this.handlers = handlers.stream().collect(Collectors.toMap(TaskHandler::type, Function.identity()));
    }

    @Override
    public Task enqueue(String type, Integer jobId) {
        return tasks.save(new Task(type, jobId));
    }

    @Override
    public Optional<Task> claimNext() {
        return transaction.execute(status -> tasks.claimNext());
    }

    @Override
    public boolean processOne() {
        Optional<Task> claimed = claimNext();
        if (claimed.isEmpty()) {
            return false;
        }
        Task task = claimed.get();
        long start = System.nanoTime();
        log.info("task {} ({}, job {}) started, attempt {}", task.getId(), task.getType(), task.getJobId(), task.getAttempts());
        // The handler runs outside any transaction: it can take minutes and must not hold the database.
        try {
            TaskHandler handler = handlers.get(task.getType());
            if (handler == null) {
                throw new IllegalStateException("no handler for task type \"" + task.getType() + "\"");
            }
            handler.handle(task);
            task.done();
            log.info("task {} ({}) done in {} s", task.getId(), task.getType(), (System.nanoTime() - start) / 1_000_000_000);
        } catch (QuotaExceededException e) {
            task.waitUntil(e.retryAt(), e.getMessage());
            log.info("task {} ({}) waits until {}: {}", task.getId(), task.getType(), e.retryAt(), e.getMessage());
        } catch (Exception e) {
            String message = shorten(e);
            log.warn("task {} ({}) failed: {}", task.getId(), task.getType(), message);
            if (task.getAttempts() >= MAX_ATTEMPTS) {
                task.fail(message);
            } else {
                // 2 minutes after the first failure, 4 after the second
                task.retryAt(Task.now().plusMinutes(task.getAttempts() * 2L), message);
            }
        }
        tasks.save(task);
        return true;
    }

    @Override
    public void recover() {
        for (Task task : tasks.findByStatus(TaskStatus.RUNNING)) {
            log.warn("task {} ({}) was cut off when the app stopped", task.getId(), task.getType());
            if (task.getAttempts() >= MAX_ATTEMPTS) {
                task.fail("the app stopped while running this task " + MAX_ATTEMPTS + " times");
            } else {
                task.retryAt(Task.now(), "the app stopped while running this task");
            }
            tasks.save(task);
        }
    }

    @Override
    public List<Task> latest() {
        return tasks.findTop50ByOrderByIdDesc();
    }

    private static String shorten(Exception e) {
        String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        return message.length() > 500 ? message.substring(0, 500) : message;
    }
}
