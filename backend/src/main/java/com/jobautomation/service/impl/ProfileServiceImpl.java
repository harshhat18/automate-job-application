package com.jobautomation.service.impl;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import com.jobautomation.dto.Profile;
import com.jobautomation.service.ProfileService;
import com.jobautomation.service.SettingsService;

@Service
@Transactional
public class ProfileServiceImpl implements ProfileService {

    private static final String[] CONTACT = {"name", "email", "phone", "linkedin", "github", "city"};

    private final SettingsService settings;
    private final JsonMapper json;

    ProfileServiceImpl(SettingsService settings, JsonMapper json) {
        this.settings = settings;
        this.json = json;
    }

    @Override
    public Profile profile() {
        Map<String, String> contact = json.readValue(settings.get("profile", "{}"), new TypeReference<>() {
        });
        return new Profile(
                contact.getOrDefault("name", ""), contact.getOrDefault("email", ""), contact.getOrDefault("phone", ""),
                contact.getOrDefault("linkedin", ""), contact.getOrDefault("github", ""), contact.getOrDefault("city", ""),
                settings.get("preferences", ""), settings.get("resume_master", ""), settings.get("filter_locations", ""),
                settings.get("filter_title_include", ""), settings.get("filter_title_exclude", ""));
    }

    @Override
    public void save(Profile p) {
        String[] values = {p.name(), p.email(), p.phone(), p.linkedin(), p.github(), p.city()};
        Map<String, String> contact = new LinkedHashMap<>();
        for (int i = 0; i < CONTACT.length; i++) {
            contact.put(CONTACT[i], values[i]);
        }
        settings.set("profile", json.writeValueAsString(contact));
        settings.set("preferences", p.preferences());
        settings.set("resume_master", p.resumeMaster());
        settings.set("filter_locations", p.filterLocations());
        settings.set("filter_title_include", p.filterTitleInclude());
        settings.set("filter_title_exclude", p.filterTitleExclude());
    }
}
