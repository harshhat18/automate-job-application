package com.jobautomation.browser;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** JavaScript that runs inside a web page. It lives in resources/js. */
public final class PageScripts {

    public static final String FORM_OPEN = load("form-open.js");
    public static final String READ_FIELDS = load("read-fields.js");
    public static final String NOTICE = load("notice.js");

    private PageScripts() {
    }

    private static String load(String name) {
        try (InputStream in = PageScripts.class.getResourceAsStream("/js/" + name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
