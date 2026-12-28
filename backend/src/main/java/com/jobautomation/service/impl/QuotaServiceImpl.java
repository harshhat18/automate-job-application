package com.jobautomation.service.impl;

import java.time.LocalDate;
import java.time.ZoneOffset;

import com.jobautomation.entity.ApiUsage;
import com.jobautomation.entity.ApiUsageId;
import com.jobautomation.repository.ApiUsageRepository;
import com.jobautomation.service.QuotaService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class QuotaServiceImpl implements QuotaService {

    private static final Logger log = LoggerFactory.getLogger(QuotaServiceImpl.class);

    private final ApiUsageRepository usage;

    QuotaServiceImpl(ApiUsageRepository usage) {
        this.usage = usage;
    }

    @Override
    @Transactional
    public boolean tryUse(String source, int dailyLimit, int monthlyLimit) {
        String month = LocalDate.now(ZoneOffset.UTC).toString().substring(0, 7);
        int used = usage.findBySourceAndDateStartingWith(source, month).stream().mapToInt(ApiUsage::getCalls).sum();
        return used < monthlyLimit && tryUse(source, dailyLimit);
    }

    @Override
    @Transactional
    public boolean tryUse(String source, int dailyLimit) {
        String today = LocalDate.now(ZoneOffset.UTC).toString();
        ApiUsage row = usage.findById(new ApiUsageId(source, today)).orElseGet(() -> new ApiUsage(source, today));
        if (row.getCalls() >= dailyLimit) {
            log.info("{}: today's limit of {} is used up", source, dailyLimit);
            return false;
        }
        row.add();
        usage.save(row);
        return true;
    }
}
