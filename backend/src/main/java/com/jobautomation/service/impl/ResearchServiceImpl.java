package com.jobautomation.service.impl;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.stream.Collectors;

import com.jobautomation.dto.CompanyNote;
import com.jobautomation.dto.Contact;
import com.jobautomation.dto.DraftView;
import com.jobautomation.dto.OutreachDraft;
import com.jobautomation.dto.ResearchView;
import com.jobautomation.entity.Job;
import com.jobautomation.entity.Outreach;
import com.jobautomation.entity.Research;
import com.jobautomation.enums.JobStatus;
import com.jobautomation.enums.TaskStatus;
import com.jobautomation.repository.JobRepository;
import com.jobautomation.repository.OutreachRepository;
import com.jobautomation.repository.ResearchRepository;
import com.jobautomation.repository.TaskRepository;
import com.jobautomation.service.AgentService;
import com.jobautomation.service.ContactService;
import com.jobautomation.service.ResearchService;
import com.jobautomation.service.TaskQueueService;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Agent runs take long, so no transaction is held around them. */
@Service
public class ResearchServiceImpl implements ResearchService {

    private static final Logger log = LoggerFactory.getLogger(ResearchServiceImpl.class);

    private final JobRepository jobs;
    private final ResearchRepository research;
    private final OutreachRepository outreach;
    private final TaskRepository tasks;
    private final TaskQueueService queue;
    private final AgentService agent;
    private final ContactService contacts;
    private final JsonMapper json;

    // @Lazy: the queue holds the handlers, and the handlers hold this service.
    ResearchServiceImpl(JobRepository jobs, ResearchRepository research, OutreachRepository outreach,
            TaskRepository tasks, @Lazy TaskQueueService queue, AgentService agent, ContactService contacts, JsonMapper json) {
        this.jobs = jobs;
        this.research = research;
        this.outreach = outreach;
        this.tasks = tasks;
        this.queue = queue;
        this.agent = agent;
        this.contacts = contacts;
        this.json = json;
    }

    @Override
    public void research(Integer jobId) {
        CompanyNote note = agent.research(job(jobId));
        List<Contact> people = research.findFirstByDomainAndPeopleJsonNot(note.domain(), "[]")
                .filter(r -> !note.domain().isEmpty())
                .map(this::people)
                .orElseGet(() -> contacts.find(note.domain()));
        Research row = research.findById(jobId).orElseGet(() -> new Research(jobId));
        row.update(note.summary(), note.domain(), json.writeValueAsString(people));
        research.save(row);
        log.info("job {} researched, {} contacts", jobId, people.size());
        Job job = job(jobId); // read again: the agent took a while, and you may have applied meanwhile
        if (job.getStatus() == JobStatus.SHORTLISTED) {
            job.setStatus(JobStatus.RESEARCHED);
            jobs.save(job);
        }
        if (!people.isEmpty() && !tasks.existsByJobIdAndTypeInAndStatusIn(jobId, List.of("outreach"), List.of(TaskStatus.QUEUED))) {
            queue.enqueue("outreach", jobId);
        }
    }

    @Override
    public void draft(Integer jobId) {
        Job job = job(jobId);
        Research row = research.findById(jobId)
                .orElseThrow(() -> new IllegalStateException("no research for job " + jobId + " yet"));
        Set<String> done = outreach.findByJobIdAndModeOrderById(jobId, "first").stream()
                .map(Outreach::getPerson).collect(Collectors.toSet());
        for (Contact person : people(row)) {
            if (!done.contains(person.name())) {
                OutreachDraft draft = agent.outreach(job, person, row.getSummary());
                outreach.save(new Outreach(jobId, person.name(), person.email(), json.writeValueAsString(draft)));
                log.info("job {}: one message drafted", jobId);
            }
        }
    }

    @Override
    public ResearchView view(Integer jobId) {
        job(jobId);
        Research row = research.findById(jobId).orElseGet(() -> new Research(jobId));
        List<DraftView> drafts = outreach.findByJobIdAndModeOrderById(jobId, "first").stream().map(o -> {
            OutreachDraft d = json.readValue(o.getDraftJson(), OutreachDraft.class);
            return new DraftView(o.getPerson(), o.getEmail(), d.email(), d.linkedin());
        }).toList();
        boolean working = tasks.existsByJobIdAndTypeInAndStatusIn(jobId, List.of("research", "outreach"),
                List.of(TaskStatus.QUEUED, TaskStatus.RUNNING));
        return new ResearchView(jobId, row.getSummary(), row.getDomain(), people(row), drafts, working);
    }

    private List<Contact> people(Research row) {
        return json.readValue(row.getPeopleJson(), new TypeReference<List<Contact>>() { });
    }

    private Job job(Integer jobId) {
        return jobs.findById(jobId).orElseThrow(() -> new NoSuchElementException("job " + jobId + " not found"));
    }
}
