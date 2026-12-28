package com.jobautomation.controller;

import com.jobautomation.dto.TailoredView;
import com.jobautomation.service.LatexService;
import com.jobautomation.service.ResumeService;
import com.jobautomation.service.ResumeUploadService;
import com.jobautomation.service.TailorRequestService;

import java.io.IOException;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** LaTeX goes in and out as plain text, so it can be pasted as it is. */
@RestController
@RequestMapping("/api")
public class ResumeController {

    private final ResumeService resumes;
    private final LatexService latex;
    private final TailorRequestService requests;
    private final ResumeUploadService uploads;

    ResumeController(ResumeService resumes, LatexService latex, TailorRequestService requests,
            ResumeUploadService uploads) {
        this.uploads = uploads;
        this.resumes = resumes;
        this.latex = latex;
        this.requests = requests;
    }

    /** Returns the text read from the PDF, so you can check and correct it in the profile. */
    @PostMapping(value = "/resume/pdf", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.TEXT_PLAIN_VALUE)
    String upload(@RequestPart("file") MultipartFile file) throws IOException {
        return uploads.upload(file.getBytes());
    }

    @GetMapping(value = "/resume/latex", produces = MediaType.TEXT_PLAIN_VALUE)
    String master() {
        return resumes.master();
    }

    @PutMapping(value = "/resume/latex", consumes = MediaType.TEXT_PLAIN_VALUE)
    void saveMaster(@RequestBody String text) {
        resumes.saveMaster(text);
    }

    @PostMapping(value = "/resume/latex/convert", produces = MediaType.TEXT_PLAIN_VALUE)
    String convert(@RequestParam(defaultValue = "false") boolean replace) {
        return resumes.convertMaster(replace);
    }

    @GetMapping(value = "/resume/preview.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    byte[] masterPdf() {
        return resumes.masterPdf();
    }

    /** See LaTeX you have not saved. */
    @PostMapping(value = "/resume/preview", consumes = MediaType.TEXT_PLAIN_VALUE, produces = MediaType.APPLICATION_PDF_VALUE)
    byte[] preview(@RequestBody String text) {
        return latex.pdf(text);
    }

    @PostMapping("/jobs/{jobId}/resume/tailor")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void tailor(@PathVariable Integer jobId) {
        requests.request(jobId);
    }

    @GetMapping("/jobs/{jobId}/resume")
    TailoredView tailored(@PathVariable Integer jobId) {
        return resumes.tailored(jobId);
    }

    @PutMapping(value = "/jobs/{jobId}/resume/latex", consumes = MediaType.TEXT_PLAIN_VALUE)
    void saveTailored(@PathVariable Integer jobId, @RequestBody String text) {
        resumes.saveTailored(jobId, text);
    }

    @GetMapping(value = "/jobs/{jobId}/resume/preview.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    byte[] tailoredPdf(@PathVariable Integer jobId) {
        return resumes.tailoredPdf(jobId);
    }

    @PutMapping("/jobs/{jobId}/resume/choice")
    void choose(@PathVariable Integer jobId, @RequestParam boolean useTailored) {
        resumes.choose(jobId, useTailored);
    }
}
