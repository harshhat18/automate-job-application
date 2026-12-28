package com.jobautomation.service;

import java.util.List;
import java.util.Map;

/** The two things we need from Google Sheets. */
public interface SheetClient {

    /** Every row from A1 to Z5000, the header first. Short rows are not padded. */
    List<List<String>> read();

    /** Writes single cells, such as "I2". */
    void write(Map<String, String> cells);
}
