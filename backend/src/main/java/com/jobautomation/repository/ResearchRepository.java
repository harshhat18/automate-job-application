package com.jobautomation.repository;

import com.jobautomation.entity.Research;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ResearchRepository extends JpaRepository<Research, Integer> {

    /** People already looked up for this company, so no second credit is spent. */
    java.util.Optional<Research> findFirstByDomainAndPeopleJsonNot(String domain, String peopleJson);
}
