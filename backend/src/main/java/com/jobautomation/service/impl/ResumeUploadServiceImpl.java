package com.jobautomation.service.impl;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import com.jobautomation.service.ResumeUploadService;
import com.jobautomation.service.SettingsService;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ResumeUploadServiceImpl implements ResumeUploadService {

    private static final Logger log = LoggerFactory.getLogger(ResumeUploadServiceImpl.class);
    private static final int MAX_BYTES = 5 * 1024 * 1024;

    private final SettingsService settings;
    private final Path file;

    ResumeUploadServiceImpl(SettingsService settings, @Value("${app.data-dir}") String dataDir) {
        this.settings = settings;
        this.file = Path.of(dataDir, "resume", "resume.pdf");
    }

    @Override
    public String upload(byte[] pdf) {
        if (pdf.length == 0) {
            throw new IllegalArgumentException("the file is empty");
        }
        if (pdf.length > MAX_BYTES) {
            throw new IllegalArgumentException("the file is bigger than 5 MB");
        }
        if (!new String(pdf, 0, Math.min(pdf.length, 5), StandardCharsets.ISO_8859_1).equals("%PDF-")) {
            throw new IllegalArgumentException("this is not a PDF file");
        }
        String text;
        try (PDDocument document = Loader.loadPDF(pdf)) {
            text = new PDFTextStripper().getText(document)
                    .replace("\r", "").replaceAll("[ \t]+\n", "\n").replaceAll("\n{3,}", "\n\n").strip();
        } catch (IOException e) {
            throw new IllegalArgumentException("the PDF could not be read (damaged or password-protected)");
        }
        if (text.length() < 50) {
            throw new IllegalArgumentException("no text found. It may be a scanned image: export a text PDF instead");
        }
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, pdf);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        settings.set("resume_master", text);
        log.info("resume PDF uploaded: {} KB, {} characters of text", pdf.length / 1024, text.length());
        return text;
    }
}
