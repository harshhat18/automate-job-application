package com.jobautomation.service;

import com.jobautomation.browser.BrowserSession;

public interface BrowserService {

    /** A fresh browser, out of sight unless visible. */
    BrowserSession open(boolean visible);

    /** A window with a saved profile, so you sign in once and stay signed in. No password is stored by us. */
    BrowserSession openSignedIn();
}
