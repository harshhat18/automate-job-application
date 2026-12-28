package com.jobautomation.converter;

import java.util.Locale;

import com.jobautomation.enums.JobStatus;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** The database keeps lower-case words, as the first version did. */
@Converter
public class JobStatusConverter implements AttributeConverter<JobStatus, String> {

    @Override
    public String convertToDatabaseColumn(JobStatus status) {
        return status == null ? null : status.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public JobStatus convertToEntityAttribute(String text) {
        return text == null ? null : JobStatus.valueOf(text.toUpperCase(Locale.ROOT));
    }
}
