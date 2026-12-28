package com.jobautomation.service;

import com.jobautomation.dto.AppSettings;

public interface SettingsService {

    String get(String key, String fallback);

    void set(String key, String value);

    AppSettings appSettings();

    void save(AppSettings settings);
}
