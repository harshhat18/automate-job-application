package com.jobautomation.service;

import java.util.List;

import com.jobautomation.dto.Contact;

public interface ContactService {

    /** Up to three people at this company. Empty without a key, over the limit, or on any error. */
    List<Contact> find(String domain);
}
