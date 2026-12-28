package com.jobautomation.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import com.jobautomation.entity.Task;
import com.jobautomation.enums.TaskStatus;
import com.jobautomation.exception.QuotaExceededException;
import com.jobautomation.handler.TaskHandler;
import com.jobautomation.repository.TaskRepository;

@SpringBootTest
@Import(TaskQueueServiceTest.FakeHandlers.class)
class TaskQueueServiceTest {

    static final LocalDateTime FAR_FUTURE = LocalDateTime.of(2999, 1, 1, 0, 0);

    @TestConfiguration
    static class FakeHandlers {
        @Bean
        TaskHandler broken() {
            return handler("broken", () -> {
                throw new IllegalStateException("boom");
            });
        }

        @Bean
        TaskHandler limited() {
            return handler("limited", () -> {
                throw new QuotaExceededException("serpapi", FAR_FUTURE);
            });
        }

        private static TaskHandler handler(String type, Runnable work) {
            return new TaskHandler() {
                public String type() {
                    return type;
                }

                public void handle(Task task) {
                    work.run();
                }
            };
        }
    }

    @Autowired TaskQueueService queue;
    @Autowired TaskRepository tasks;
    @Autowired JdbcTemplate sql;

    @BeforeEach
    void empty() {
        tasks.deleteAll();
    }

    private Task reload(Task task) {
        return tasks.findById(task.getId()).orElseThrow();
    }

    private void makeDue() {
        sql.update("UPDATE tasks SET run_after = '2000-01-01 00:00:00'");
    }

    @Test
    void takesTheOldestTaskOnceThenNothing() {
        Task first = queue.enqueue("ping", null);
        queue.enqueue("ping", 7);

        Task claimed = queue.claimNext().orElseThrow();
        assertThat(claimed.getId()).isEqualTo(first.getId());
        assertThat(claimed.getStatus()).isEqualTo(TaskStatus.RUNNING);
        assertThat(claimed.getAttempts()).isEqualTo(1);
        assertThat(queue.claimNext().orElseThrow().getId()).isNotEqualTo(first.getId());
        assertThat(queue.claimNext()).isEmpty();
    }

    @Test
    void aTaskForLaterIsNotTaken() {
        queue.enqueue("ping", null);
        sql.update("UPDATE tasks SET run_after = '2999-01-01 00:00:00'");
        assertThat(queue.claimNext()).isEmpty();
    }

    @Test
    void successMarksTheTaskDone() {
        Task task = queue.enqueue("ping", null);
        assertThat(queue.processOne()).isTrue();
        assertThat(reload(task).getStatus()).isEqualTo(TaskStatus.DONE);
        assertThat(queue.processOne()).isFalse();
    }

    @Test
    void failuresWaitThenGiveUpAfterThreeAttempts() {
        Task task = queue.enqueue("broken", null);
        queue.processOne();
        assertThat(reload(task).getStatus()).isEqualTo(TaskStatus.QUEUED);
        assertThat(reload(task).getError()).isEqualTo("boom");
        assertThat(queue.claimNext()).isEmpty(); // still waiting out the delay

        makeDue();
        queue.processOne();
        makeDue();
        queue.processOne();
        assertThat(reload(task).getStatus()).isEqualTo(TaskStatus.FAILED);
        assertThat(reload(task).getAttempts()).isEqualTo(3);
    }

    @Test
    void aUsedUpLimitWaitsWithoutLosingAnAttempt() {
        Task task = queue.enqueue("limited", null);
        queue.processOne();
        assertThat(reload(task).getStatus()).isEqualTo(TaskStatus.QUEUED);
        assertThat(reload(task).getAttempts()).isZero();
        assertThat(reload(task).getRunAfter()).isEqualTo(FAR_FUTURE);
    }

    @Test
    void anUnknownTaskTypeIsAnError() {
        Task task = queue.enqueue("nonsense", null);
        queue.processOne();
        assertThat(reload(task).getError()).contains("no handler");
    }

    @Test
    void aTaskCutOffByACrashGoesBackInLine() {
        Task task = queue.enqueue("ping", null);
        queue.claimNext();
        queue.recover();
        assertThat(reload(task).getStatus()).isEqualTo(TaskStatus.QUEUED);
    }

    @Test
    void aTaskThatKeepsCrashingTheAppIsGivenUp() {
        Task task = queue.enqueue("ping", null);
        for (int i = 0; i < 3; i++) {
            makeDue();
            queue.claimNext();
            queue.recover();
        }
        assertThat(List.of(reload(task).getStatus())).containsExactly(TaskStatus.FAILED);
    }
}
