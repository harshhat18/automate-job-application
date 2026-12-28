package com.jobautomation.controller;

import com.jobautomation.service.SheetRequestService;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sheet")
public class SheetController {

    private final SheetRequestService requests;

    SheetController(SheetRequestService requests) {
        this.requests = requests;
    }

    /** The result shows in /api/tasks, then in the sheet itself. */
    @PostMapping("/sync")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void sync() {
        requests.requestSync();
    }
}
