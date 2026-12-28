package com.jobautomation.service;

public interface ResumeUploadService {

    /** Saves the PDF that applications attach, and returns its text, which becomes your master resume. */
    String upload(byte[] pdf);
}
