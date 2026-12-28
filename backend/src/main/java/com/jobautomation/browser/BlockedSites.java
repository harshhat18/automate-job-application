package com.jobautomation.browser;

import java.net.URI;
import java.util.regex.Pattern;

/** Sites this app never opens. Jobs there are applied to by hand. */
public final class BlockedSites {

    private static final Pattern HOSTS = Pattern.compile("(^|\\.)(naukri\\.com|linkedin\\.com|indeed\\.[a-z.]{2,6})$", Pattern.CASE_INSENSITIVE);

    private BlockedSites() {
    }

    public static boolean matches(String url) {
        try {
            String host = URI.create(url.strip()).getHost();
            return host != null && HOSTS.matcher(host).find();
        } catch (RuntimeException e) {
            return false; // not a readable link; opening it fails by itself
        }
    }
}
