package com.jobautomation.adapter;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.jobautomation.dto.FieldAnswer;

/** Small helpers the form adapters share. */
public final class FormText {

    private FormText() {
    }

    /** Matches exactly this text, whatever the capitals and outer spaces. */
    public static Pattern exact(String text) {
        return Pattern.compile("^\\s*" + escape(text) + "\\s*$", Pattern.CASE_INSENSITIVE);
    }

    // Not Pattern.quote: the browser runs this expression and does not understand \Q...\E.
    public static String escape(String text) {
        return text.replaceAll("[.*+?^${}()|\\[\\]\\\\]", "\\\\$0");
    }

    public static Map<String, String> byId(List<FieldAnswer> answers) {
        return answers.stream().collect(Collectors.toMap(FieldAnswer::id, a -> a.answer() == null ? "" : a.answer(), (a, b) -> b));
    }

    public static boolean missing(String answer) {
        return answer == null || answer.isEmpty() || "UNKNOWN".equals(answer);
    }

    /** The same link with the form's last path part ("apply", "application") and no tracking. */
    public static String withLastPart(String url, String part) {
        URI u = URI.create(url);
        String path = u.getRawPath().replaceFirst("/(" + part + ")?/?$", "") + "/" + part;
        return u.getScheme() + "://" + u.getRawAuthority() + path;
    }

    public static String firstName(String name) {
        return name.strip().split("\\s+", 2)[0];
    }

    public static String lastName(String name) {
        String[] parts = name.strip().split("\\s+", 2);
        return parts.length > 1 ? parts[1] : "";
    }
}
