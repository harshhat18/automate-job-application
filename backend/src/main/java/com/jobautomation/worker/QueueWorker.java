package com.jobautomation.worker;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import com.jobautomation.service.TaskQueueService;

/** The one background thread that works through the queue. Spring starts and stops it with the app. */
@Component
@ConditionalOnProperty(name = "app.worker.enabled", havingValue = "true")
class QueueWorker implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(QueueWorker.class);

    private final TaskQueueService queue;
    private final long pollMs;
    private CountDownLatch stopSignal;
    private Thread thread;

    QueueWorker(TaskQueueService queue, @Value("${app.worker.poll-ms}") long pollMs) {
        this.queue = queue;
        this.pollMs = pollMs;
    }

    @Override
    public void start() {
        queue.recover();
        stopSignal = new CountDownLatch(1);
        thread = new Thread(this::work, "queue-worker");
        thread.start();
        log.info("queue worker started");
    }

    private void work() {
        boolean busy = false;
        try {
            // While there is work, don\x27t wait. When the queue is empty, wait, but wake at once if told to stop.
            while (!stopSignal.await(busy ? 0 : pollMs, TimeUnit.MILLISECONDS)) {
                try {
                    busy = queue.processOne();
                } catch (RuntimeException e) {
                    log.error("queue worker: could not read or update the queue", e);
                    busy = false;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void stop() {
        log.info("queue worker stopping");
        stopSignal.countDown();
        try {
            thread.join(10_000); // let the current task finish
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        thread = null;
    }

    @Override
    public boolean isRunning() {
        return thread != null;
    }
}
