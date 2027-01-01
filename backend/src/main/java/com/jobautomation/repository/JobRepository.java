package com.jobautomation.repository;

import java.util.List;
import java.util.Optional;

import com.jobautomation.entity.Job;
import com.jobautomation.enums.JobStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JobRepository extends JpaRepository<Job, Integer> {

    Optional<Job> findFirstByApplyUrlInOrUrlInOrderById(List<String> applyUrls, List<String> urls);

    /** Is the same posting already applied to under another row? */
    boolean existsByApplyUrlAndStatusAndIdNot(String applyUrl, JobStatus status, Integer id);

    boolean existsByDedupeKey(String dedupeKey);

    Optional<Job> findFirstByApplyUrlOrDedupeKey(String applyUrl, String dedupeKey);

    List<Job> findTop200ByOrderByIdDesc();

    List<Job> findByScoreIsNullAndStatus(JobStatus status);

    List<Job> findTop200ByStatusOrderByScoreDesc(JobStatus status);

    /** locate() rather than like, so % and _ in the text mean themselves. */
    @Query("""
            select j from Job j where (:status is null or j.status = :status)
            and (locate(lower(:text), lower(j.company)) > 0 or locate(lower(:text), lower(j.title)) > 0)
            order by j.id desc limit 200""")
    List<Job> search(@Param("text") String text, @Param("status") JobStatus status);
}
