package com.jobautomation.converter;

import java.util.Locale;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import com.jobautomation.enums.TaskStatus;

/** The database keeps lower-case words, as the first version did. */
@Converter
public class TaskStatusConverter implements AttributeConverter<TaskStatus, String> {

    @Override
    public String convertToDatabaseColumn(TaskStatus status) {
        return status.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public TaskStatus convertToEntityAttribute(String text) {
        return TaskStatus.valueOf(text.toUpperCase(Locale.ROOT));
    }
}
