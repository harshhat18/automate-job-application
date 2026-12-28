package com.jobautomation.dto;

/** One search: what, and where. */
public record Query(String term, String location) {

    /** "java developer in bengaluru" becomes a term and a place, which job sites want apart. */
    public static Query of(String text, String fallbackLocation) {
        String t = text.strip().replaceAll("^-+", ""); // never read as a command option
        int in = t.toLowerCase().lastIndexOf(" in ");
        return in > 0 ? new Query(t.substring(0, in).strip(), t.substring(in + 4).strip()) : new Query(t, fallbackLocation);
    }
}
