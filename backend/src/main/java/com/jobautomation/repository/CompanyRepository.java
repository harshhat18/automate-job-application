package com.jobautomation.repository;

import com.jobautomation.entity.Company;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CompanyRepository extends JpaRepository<Company, Integer> {

    boolean existsByAtsAndSlug(String ats, String slug);
}
