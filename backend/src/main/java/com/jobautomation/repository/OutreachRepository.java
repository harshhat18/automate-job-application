package com.jobautomation.repository;

import java.util.List;

import com.jobautomation.entity.Outreach;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OutreachRepository extends JpaRepository<Outreach, Integer> {

    List<Outreach> findByJobIdAndModeOrderById(Integer jobId, String mode);
}
