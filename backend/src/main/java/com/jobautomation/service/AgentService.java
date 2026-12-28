package com.jobautomation.service;

import java.util.List;
import java.util.Map;

import com.jobautomation.dto.CompanyNote;
import com.jobautomation.dto.Contact;
import com.jobautomation.dto.Fit;
import com.jobautomation.dto.OutreachDraft;
import com.jobautomation.dto.FieldAnswer;
import com.jobautomation.dto.Question;
import com.jobautomation.entity.Job;

/** Asks the AI agents and checks what comes back. */
public interface AgentService {

    List<FieldAnswer> answer(Job job, List<Question> questions);

    /** A fit score from 0 to 100 for each job id. A job the agent skipped is missing from the result. */
    Map<Integer, Fit> score(List<Job> jobs);

    /** A short note on the company and its website domain. */
    CompanyNote research(Job job);

    /** An email and a LinkedIn note for one person, for you to send yourself. */
    OutreachDraft outreach(Job job, Contact person, String companyNote);
}
