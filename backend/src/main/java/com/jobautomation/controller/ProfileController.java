package com.jobautomation.controller;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.jobautomation.dto.Profile;
import com.jobautomation.service.ProfileService;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final ProfileService service;

    ProfileController(ProfileService service) {
        this.service = service;
    }


    @GetMapping
    Profile get() {
        return service.profile();
    }

    @PutMapping
    Profile save(@Valid @RequestBody Profile body) {
        service.save(body);
        return service.profile();
    }
}
