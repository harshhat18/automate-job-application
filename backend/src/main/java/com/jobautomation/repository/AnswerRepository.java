package com.jobautomation.repository;

import java.util.List;

import com.jobautomation.entity.Answer;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AnswerRepository extends JpaRepository<Answer, Integer> {

    List<Answer> findByPattern(String pattern);
}
