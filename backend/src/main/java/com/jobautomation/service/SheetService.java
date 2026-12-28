package com.jobautomation.service;

public interface SheetService {

    /** Queues an application for each new row of the sheet. */
    void sync();

    /** Writes how one job stands back to its row. */
    void report(Integer jobId);
}
