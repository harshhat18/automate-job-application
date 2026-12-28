package com.jobautomation.service;

import java.util.List;

import com.jobautomation.dto.CompanyRequest;
import com.jobautomation.dto.CompanyView;

public interface CompanyService {

    List<CompanyView> all();

    /** Checks the board exists before saving it, so a typo is caught now. */
    CompanyView add(CompanyRequest request);

    /** A paused company is not searched. */
    void setActive(Integer id, boolean active);

    void delete(Integer id);
}
