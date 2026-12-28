package com.jobautomation.controller;

import java.util.List;

import com.jobautomation.dto.CompanyRequest;
import com.jobautomation.dto.CompanyView;
import com.jobautomation.service.CompanyService;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/companies")
public class CompanyController {

    private final CompanyService companies;

    CompanyController(CompanyService companies) {
        this.companies = companies;
    }

    @GetMapping
    List<CompanyView> all() {
        return companies.all();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    CompanyView add(@RequestBody CompanyRequest body) {
        return companies.add(body);
    }

    @PutMapping("/{id}/active")
    void setActive(@PathVariable Integer id, @RequestParam boolean value) {
        companies.setActive(id, value);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Integer id) {
        companies.delete(id);
    }
}
