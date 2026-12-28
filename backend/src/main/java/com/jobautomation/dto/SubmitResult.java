package com.jobautomation.dto;

/** What happened after pressing Submit. Human means a CAPTCHA (or similar) is waiting and nothing was sent. */
public record SubmitResult(boolean ok, boolean human, String message, String proof) {

    public static SubmitResult sent(String proof) {
        return new SubmitResult(true, false, "submitted", proof);
    }

    public static SubmitResult needsPerson() {
        return new SubmitResult(false, true, "the site asks for a CAPTCHA", null);
    }

    public static SubmitResult failed(String message) {
        return new SubmitResult(false, false, message, null);
    }
}
