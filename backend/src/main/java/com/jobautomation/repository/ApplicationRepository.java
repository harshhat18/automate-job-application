package com.jobautomation.repository;

import java.util.List;
import java.util.Optional;

import com.jobautomation.entity.Application;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationRepository extends JpaRepository<Application, Integer> {

    long countByModeAndSubmittedAtStartingWith(String mode, String day);

    Optional<Application> findByJobId(Integer jobId);

    List<Application> findAllByOrderByIdDesc();
}
