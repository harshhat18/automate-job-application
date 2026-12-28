package com.jobautomation.repository;

import com.jobautomation.entity.ApiUsage;
import com.jobautomation.entity.ApiUsageId;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ApiUsageRepository extends JpaRepository<ApiUsage, ApiUsageId> {

    java.util.List<ApiUsage> findBySourceAndDateStartingWith(String source, String month);
}
