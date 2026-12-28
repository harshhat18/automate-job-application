package com.jobautomation.repository;

import java.util.List;
import java.util.Optional;

import com.jobautomation.entity.Job;
import com.jobautomation.enums.JobStatus;

import org.springframework.data.jpa.repository.JpaRepository;

public interface JobRepository extends JpaRepository<Job, Integer> {

    Optional<Job> findFirstByApplyUrlInOrUrlInOrderById(List<String> applyUrls, List<String> urls);

    /** Is the same posting already applied to under another row? */
    boolean existsByApplyUrlAndStatusAndIdNot(String applyUrl, JobStatus status, Integer id);

    boolean existsByDedupeKey(String dedupeKey);

    Optional<Job> findFirstByApplyUrlOrDedupeKey(String applyUrl, String dedupeKey);

    List<Job> findTop200ByOrderByIdDesc();

    List<Job> findByScoreIsNullAndStatus(JobStatus status);

    List<Job> findTop200ByStatusOrderByScoreDesc(JobStatus status);
}
