package com.jobautomation.service;

import com.jobautomation.dto.Profile;

public interface ProfileService {

    Profile profile();

    void save(Profile profile);
}
