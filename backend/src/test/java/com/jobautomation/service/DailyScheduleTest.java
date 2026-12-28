package com.jobautomation.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.config.ScheduledTaskHolder;

/** The times are read at start-up, so a typing mistake in one fails here. Nothing is run. */
@SpringBootTest(properties = {"app.data-dir=target/schedule-test", "app.worker.enabled=true"})
class DailyScheduleTest {

    @Autowired ScheduledTaskHolder schedule;

    @Test
    void hasThreeDailyTimes() {
        assertThat(schedule.getScheduledTasks()).hasSize(3);
    }
}
