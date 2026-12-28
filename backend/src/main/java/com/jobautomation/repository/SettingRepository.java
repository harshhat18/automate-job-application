package com.jobautomation.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.jobautomation.entity.Setting;

public interface SettingRepository extends JpaRepository<Setting, String> {
}
