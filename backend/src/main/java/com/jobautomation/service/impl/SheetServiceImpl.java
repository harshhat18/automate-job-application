package com.jobautomation.service.impl;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.jobautomation.entity.Application;
import com.jobautomation.entity.Job;
import com.jobautomation.enums.JobStatus;
import com.jobautomation.repository.ApplicationRepository;
import com.jobautomation.repository.JobRepository;
import com.jobautomation.service.ApplicationService;
import com.jobautomation.service.SettingsService;
import com.jobautomation.service.SheetClient;
import com.jobautomation.service.SheetService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class SheetServiceImpl implements SheetService {

    private static final Logger log = LoggerFactory.getLogger(SheetServiceImpl.class);

    private static final Map<JobStatus, String> LABELS = Map.of(
            JobStatus.APPLIED, "Applied", JobStatus.AWAITING_REVIEW, "Awaiting review",
            JobStatus.NEEDS_INPUT, "Needs input", JobStatus.MANUAL_APPLY, "Manual apply", JobStatus.FAILED, "Failed",
            JobStatus.REJECTED, "Rejected", JobStatus.DUPLICATE, "Duplicate: already processed");

    private final SheetClient sheet;
    private final JobRepository jobs;
    private final ApplicationRepository applications;
    private final ApplicationService applying;
    private final SettingsService settings;
    private final TransactionTemplate transaction;

    SheetServiceImpl(SheetClient sheet, JobRepository jobs, ApplicationRepository applications,
            ApplicationService applying, SettingsService settings, TransactionTemplate transaction) {
        this.sheet = sheet;
        this.jobs = jobs;
        this.applications = applications;
        this.applying = applying;
        this.settings = settings;
        this.transaction = transaction;
    }

    @Override
    public void sync() {
        List<List<String>> rows = sheet.read();
        Map<String, String> writes = new LinkedHashMap<>();
        Map<String, Integer> columns = columns(rows, writes);
        // A limit, so a big first sync can't open hundreds of browsers.
        int max = Integer.parseInt(settings.get("sheet_max_per_sync", "20"));
        int added = 0;
        for (int i = 1; i < rows.size() && added < max; i++) {
            List<String> row = rows.get(i);
            int number = i + 1; // as the sheet shows it
            String link = value(row, columns, "apply link");
            if (!value(row, columns, "status").isEmpty() || !link.matches("(?i)https?://\\S+")) {
                continue; // already handled, or nothing to open
            }
            String company = value(row, columns, "company");
            String title = value(row, columns, "job title");
            String location = value(row, columns, "location");
            String key = company.isEmpty() || title.isEmpty() ? "url:" + link : Job.dedupeKey(company, title, location);
            Job old = jobs.findFirstByApplyUrlOrDedupeKey(link, key).orElse(null);
            String status;
            if (old == null) {
                String about = value(row, columns, "fit with resume");
                transaction.executeWithoutResult(t -> applying.applyNow(
                        jobs.save(Job.fromSheet(key, company, title, location, link, about, number)).getId()));
                added++;
                status = "Queued";
            } else if (Integer.valueOf(number).equals(old.getSheetRow())) {
                status = LABELS.getOrDefault(old.getStatus(), "Queued"); // we queued it, but the sheet was not marked
            } else {
                status = LABELS.get(JobStatus.DUPLICATE);
            }
            writes.put(cell(columns, "status", number), status);
            writes.put(cell(columns, "processed at", number), now());
        }
        if (!writes.isEmpty()) {
            sheet.write(writes);
        }
        log.info("sheet sync: {} rows read, {} queued", rows.size(), added);
    }

    @Override
    public void report(Integer jobId) {
        Job job = jobs.findById(jobId).orElse(null);
        if (job == null || job.getSheetRow() == null || !LABELS.containsKey(job.getStatus())) {
            return;
        }
        List<List<String>> rows = sheet.read();
        Map<String, String> writes = new LinkedHashMap<>();
        Map<String, Integer> columns = columns(rows, writes);
        int number = rowOf(job, rows, columns);
        if (number == 0) {
            return; // the row was deleted
        }
        String why = applications.findByJobId(jobId).map(Application::getError).orElse("");
        why = why == null ? "" : why.substring(0, Math.min(why.length(), 300));
        writes.put(cell(columns, "status", number), LABELS.get(job.getStatus()));
        writes.put(cell(columns, "processed at", number), now());
        writes.put(cell(columns, "failure reason", number), why);
        sheet.write(writes);
        log.info("sheet row {} updated for job {}", number, jobId);
    }

    // Rows move when you sort or delete, so the link decides which row is this job's.
    private static int rowOf(Job job, List<List<String>> rows, Map<String, Integer> columns) {
        int saved = job.getSheetRow();
        if (saved <= rows.size() && value(rows.get(saved - 1), columns, "apply link").equals(job.getApplyUrl())) {
            return saved;
        }
        for (int i = 1; i < rows.size(); i++) {
            if (value(rows.get(i), columns, "apply link").equals(job.getApplyUrl())) {
                return i + 1;
            }
        }
        return 0;
    }

    /** Where each heading is. Our own two columns are added at the end if they are missing. */
    private static Map<String, Integer> columns(List<List<String>> rows, Map<String, String> writes) {
        List<String> header = rows.isEmpty() ? List.of() : rows.get(0);
        Map<String, Integer> columns = new HashMap<>();
        for (int i = 0; i < header.size(); i++) {
            columns.put(header.get(i).strip().toLowerCase(), i);
        }
        for (String needed : List.of("job title", "company", "apply link", "status")) {
            if (!columns.containsKey(needed)) {
                throw new IllegalStateException("the sheet has no \"" + needed + "\" column in row 1");
            }
        }
        int next = header.size();
        for (String added : List.of("Processed At", "Failure Reason")) {
            if (!columns.containsKey(added.toLowerCase())) {
                columns.put(added.toLowerCase(), next);
                writes.put((char) ('A' + next) + "1", added);
                next++;
            }
        }
        if (next > 26) {
            throw new IllegalStateException("the sheet has too many columns (the limit is A to Z)");
        }
        return columns;
    }

    private static String value(List<String> row, Map<String, Integer> columns, String name) {
        Integer i = columns.get(name);
        return i == null || i >= row.size() ? "" : row.get(i).strip();
    }

    private static String cell(Map<String, Integer> columns, String name, int row) {
        return (char) ('A' + columns.get(name)) + "" + row;
    }

    private static String now() {
        return Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();
    }
}
