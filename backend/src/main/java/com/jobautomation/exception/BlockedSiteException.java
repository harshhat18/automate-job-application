package com.jobautomation.exception;

/** A link led to a site this app never opens. */
public class BlockedSiteException extends RuntimeException {

    public BlockedSiteException() {
        super("this link leads to a site the app never opens (LinkedIn, Indeed or Naukri): apply by hand");
    }
}
