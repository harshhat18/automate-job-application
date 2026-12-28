package com.jobautomation.worker;

import com.jobautomation.service.ScoreRequestService;
import com.jobautomation.service.SearchRequestService;
import com.jobautomation.service.SettingsService;
import com.jobautomation.service.SheetRequestService;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Puts the daily work in the queue, in your computer's time zone. A time that passes while the app is closed
 * is skipped. Set a time to "-" to switch it off.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.worker.enabled", havingValue = "true")
class DailySchedule {

    private static final Logger log = LoggerFactory.getLogger(DailySchedule.class);

    private final SearchRequestService search;
    private final ScoreRequestService score;
    private final SheetRequestService sheet;
    private final SettingsService settings;

    DailySchedule(SearchRequestService search, ScoreRequestService score, SheetRequestService sheet,
            SettingsService settings) {
        this.search = search;
        this.score = score;
        this.sheet = sheet;
        this.settings = settings;
    }

    @Scheduled(cron = "${app.schedule.search}")
    void search() {
        log.info("daily schedule: search");
        search.request();
    }

    /** Catches jobs that have no score yet, for example after a failed run. */
    @Scheduled(cron = "${app.schedule.score}")
    void score() {
        log.info("daily schedule: score");
        score.request();
    }

    @Scheduled(cron = "${app.schedule.sheet}")
    void sheet() {
        if (!settings.get("sheet_id", "").isBlank()) {
            log.info("daily schedule: sheet sync");
            sheet.requestSync();
        }
    }
}
