package com.jobautomation.handler.impl;

import com.jobautomation.entity.Task;
import com.jobautomation.handler.TaskHandler;
import com.jobautomation.service.SheetService;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

@Component
public class SheetReportHandler implements TaskHandler {

    private final SheetService sheet;

    // @Lazy: the sheet queues applications, and the queue holds this handler.
    SheetReportHandler(@Lazy SheetService sheet) {
        this.sheet = sheet;
    }

    @Override
    public String type() {
        return "sheet_report";
    }

    @Override
    public void handle(Task task) {
        sheet.report(task.getJobId());
    }
}
