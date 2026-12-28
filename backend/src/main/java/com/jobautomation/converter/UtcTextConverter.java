package com.jobautomation.converter;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** SQLite has no date type. Times are UTC text, the same format as CURRENT_TIMESTAMP, so they compare correctly. */
@Converter
public class UtcTextConverter implements AttributeConverter<LocalDateTime, String> {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public String convertToDatabaseColumn(LocalDateTime time) {
        return time == null ? null : FORMAT.format(time);
    }

    @Override
    public LocalDateTime convertToEntityAttribute(String text) {
        return text == null ? null : LocalDateTime.parse(text, FORMAT);
    }
}
