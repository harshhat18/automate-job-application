package com.jobautomation.dto;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/** Your comma separated filters from the profile. An empty list means "anything". */
public record JobFilter(List<String> locations, List<String> include, List<String> exclude) {

    public static JobFilter of(String locations, String include, String exclude) {
        return new JobFilter(list(locations), list(include), list(exclude));
    }

    public boolean passes(String title, String location) {
        String place = city(location);
        String name = lower(title);
        return (locations.isEmpty() || locations.stream().anyMatch(l -> place.contains(city(l))))
                && (include.isEmpty() || include.stream().anyMatch(w -> has(name, w, false)))
                && exclude.stream().noneMatch(w -> has(name, w, true));
    }

    // "react" also finds "Reactjs", but "hr" must not block "Chrome": excluded words match only as whole words.
    private static boolean has(String text, String word, boolean whole) {
        return Pattern.compile("(?<![a-z0-9])" + Pattern.quote(word) + (whole ? "(?![a-z0-9])" : "")).matcher(text).find();
    }

    private static String lower(String s) {
        return s == null ? "" : s.toLowerCase();
    }

    // Job sites write both spellings.
    private static String city(String s) {
        return lower(s).replace("bangalore", "bengaluru");
    }

    private static List<String> list(String s) {
        return Arrays.stream(lower(s).split(",")).map(String::strip).filter(x -> !x.isEmpty()).toList();
    }
}
