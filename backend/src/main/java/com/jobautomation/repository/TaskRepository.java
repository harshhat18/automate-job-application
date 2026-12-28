package com.jobautomation.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.jobautomation.entity.Task;
import com.jobautomation.enums.TaskStatus;

public interface TaskRepository extends JpaRepository<Task, Integer> {

    /**
     * Takes the oldest waiting task and marks it running in one statement, so it can never be taken twice.
     * Hand-written SQL: two separate JPA calls (find, then save) would leave a gap between them.
     */
    @Query(value = """
            UPDATE tasks SET status = 'running', attempts = attempts + 1
            WHERE id = (SELECT id FROM tasks WHERE status = 'queued' AND run_after <= CURRENT_TIMESTAMP ORDER BY id LIMIT 1)
            RETURNING *""", nativeQuery = true)
    Optional<Task> claimNext();

    boolean existsByJobIdAndTypeInAndStatusIn(Integer jobId, Collection<String> types, Collection<TaskStatus> statuses);

    List<Task> findByStatus(TaskStatus status);

    List<Task> findTop50ByOrderByIdDesc();

    List<Task> findTop20ByJobIdOrderByIdDesc(Integer jobId);

    boolean existsByTypeAndStatusIn(String type, Collection<TaskStatus> statuses);
}
