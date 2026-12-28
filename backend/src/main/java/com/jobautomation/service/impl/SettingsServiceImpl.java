package com.jobautomation.service.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.jobautomation.dto.AppSettings;
import com.jobautomation.entity.Setting;
import com.jobautomation.repository.SettingRepository;
import com.jobautomation.service.SettingsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
@Transactional
public class SettingsServiceImpl implements SettingsService {

    private static final Logger log = LoggerFactory.getLogger(SettingsServiceImpl.class);

    private final SettingRepository settings;

    SettingsServiceImpl(SettingRepository settings) {
        this.settings = settings;
    }

    @Override
    public String get(String key, String fallback) {
        return settings.findById(key).map(Setting::getValue).orElse(fallback);
    }

    @Override
    public void set(String key, String value) {
        settings.save(new Setting(key, value));
        log.debug("setting {} saved", key); // the name only
    }

    @Override
    public AppSettings appSettings() {
        return new AppSettings(
                get("review_mode", "review"),
                Integer.valueOf(get("score_threshold", "60")),
                Integer.valueOf(get("cap_ats", "30")),
                !"0".equals(get("apply_dry_run", "1")), // dry run unless it was switched off
                get("search_queries", ""),
                get("sheet_id", ""));
    }

    @Override
    public void save(AppSettings s) {
        set("review_mode", s.reviewMode());
        set("score_threshold", s.scoreThreshold().toString());
        set("cap_ats", s.capAts().toString());
        set("apply_dry_run", s.dryRun() ? "1" : "0");
        set("search_queries", s.searchQueries());
        set("sheet_id", s.sheetId().trim());
    }
}
