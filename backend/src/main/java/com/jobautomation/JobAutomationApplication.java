package com.jobautomation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class JobAutomationApplication {

    public static void main(String[] args) throws IOException {
        // SQLite creates the file, but not the folder it sits in.
        Files.createDirectories(Path.of(System.getProperty("app.data-dir", "../data")));
        SpringApplication.run(JobAutomationApplication.class, args);
    }
}
