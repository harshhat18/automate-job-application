package com.jobautomation.source;

import java.util.List;

import com.jobautomation.dto.FoundJob;
import com.jobautomation.dto.SearchCriteria;

/** A place jobs come from. */
public interface JobSource {

    String name();

    List<FoundJob> search(SearchCriteria criteria);
}
