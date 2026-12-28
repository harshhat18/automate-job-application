package com.jobautomation.service.impl;

import java.io.IOException;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.jobautomation.dto.CompanyRequest;
import com.jobautomation.dto.CompanyView;
import com.jobautomation.entity.Company;
import com.jobautomation.repository.CompanyRepository;
import com.jobautomation.service.CompanyService;
import com.jobautomation.source.impl.BoardSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class CompanyServiceImpl implements CompanyService {

    private static final Logger log = LoggerFactory.getLogger(CompanyServiceImpl.class);
    private static final Pattern LINK = Pattern.compile(
            "^https://(?:(job-boards|boards)\\.greenhouse\\.io|jobs\\.(lever|eu\\.lever|ashbyhq)\\.(?:co|com))/([\\w.-]+)",
            Pattern.CASE_INSENSITIVE);

    private final CompanyRepository companies;
    private final BoardSource boards;

    CompanyServiceImpl(CompanyRepository companies, BoardSource boards) {
        this.companies = companies;
        this.boards = boards;
    }

    @Override
    public List<CompanyView> all() {
        return companies.findAll().stream()
                .sorted(Comparator.comparing((Company c) -> String.valueOf(c.getName()), String.CASE_INSENSITIVE_ORDER))
                .map(c -> view(c, null)).toList();
    }

    @Override
    public CompanyView add(CompanyRequest request) {
        String ats = text(request.ats()).toLowerCase();
        String slug = text(request.slug());
        String link = text(request.link());
        if (!link.isEmpty()) {
            Matcher m = LINK.matcher(link);
            if (!m.find()) {
                throw new IllegalArgumentException("that link is not a Greenhouse, Lever or Ashby page");
            }
            ats = m.group(1) != null ? "greenhouse" : switch (m.group(2).toLowerCase()) {
                case "lever" -> "lever";
                case "eu.lever" -> "lever-eu";
                default -> "ashby";
            };
            slug = m.group(3);
        }
        // The name goes into a web address, so only plain characters pass.
        if (!ats.matches("greenhouse|lever|lever-eu|ashby") || !slug.matches("[\\w-][\\w.-]*")) {
            throw new IllegalArgumentException("give a job link, or pick greenhouse, lever or ashby and the board name");
        }
        if (companies.existsByAtsAndSlug(ats, slug)) {
            throw new IllegalArgumentException("you are already watching this company");
        }
        String name = text(request.name()).isEmpty() ? slug : text(request.name());
        Company company = new Company(ats, slug, name);
        int open;
        try {
            open = boards.fetch(company).size();
        } catch (IOException e) {
            throw new IllegalArgumentException("not added: the board did not answer (" + e.getMessage() + ")");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted", e);
        }
        companies.save(company);
        log.info("company added: {} ({}/{}), {} open jobs", name, ats, slug, open);
        return view(company, open);
    }

    @Override
    public void setActive(Integer id, boolean active) {
        Company company = find(id);
        company.setActive(active);
        companies.save(company);
        log.info("company {} {}", company.getName(), active ? "resumed" : "paused");
    }

    @Override
    public void delete(Integer id) {
        Company company = find(id);
        companies.delete(company);
        log.info("company removed: {}", company.getName());
    }

    private Company find(Integer id) {
        return companies.findById(id).orElseThrow(() -> new NoSuchElementException("company " + id + " not found"));
    }

    private static CompanyView view(Company c, Integer open) {
        return new CompanyView(c.getId(), c.getName(), c.getAts(), c.getSlug(), c.isActive(), open);
    }

    private static String text(String value) {
        return value == null ? "" : value.strip();
    }
}
