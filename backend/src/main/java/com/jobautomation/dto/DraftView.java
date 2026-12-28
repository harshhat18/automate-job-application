package com.jobautomation.dto;

/** A message for you to send by hand. */
public record DraftView(String person, String email, EmailDraft emailDraft, LinkedinDraft linkedin) {
}
