package com.jobautomation.dto;

import java.util.List;

public record ResearchView(Integer jobId, String summary, String domain, List<Contact> contacts,
        List<DraftView> drafts, boolean working) {
}
