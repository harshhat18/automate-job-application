package com.jobautomation.service.impl;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import com.jobautomation.service.LatexService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.FileSystemUtils;

/** Runs Tectonic in an empty folder. --untrusted stops the document running other programs. */
@Service
public class LatexServiceImpl implements LatexService {

    // Overleaf templates use two pdfTeX commands that Tectonic lacks. Defined as "do nothing", on the first
    // line so error line numbers stay right.
    private static final String PDFTEX_SHIM = "\\ifdefined\\pdfglyphtounicode\\else\\def\\pdfglyphtounicode#1#2{}\\newcount\\pdfgentounicode\\fi ";

    private final String command;
    private final Path assets;

    public LatexServiceImpl(@Value("${app.latex.command}") String command, @Value("${app.latex.assets}") String assets) {
        this.command = Path.of(command).toAbsolutePath().normalize().toString();
        this.assets = Path.of(assets);
    }

    @Override
    public byte[] pdf(String latex) {
        try {
            Path dir = Files.createTempDirectory("latex");
            try {
                if (Files.isDirectory(assets)) {
                    FileSystemUtils.copyRecursively(assets, dir); // pictures your template uses
                }
                Files.writeString(dir.resolve("resume.tex"), PDFTEX_SHIM + latex);
                Path log = dir.resolve("out.log");
                Process process = new ProcessBuilder(command, "--untrusted", "resume.tex")
                        .directory(dir.toFile())
                        .redirectErrorStream(true)
                        .redirectOutput(log.toFile())
                        .start();
                if (!process.waitFor(10, TimeUnit.MINUTES)) {
                    process.destroyForcibly();
                    throw new IllegalStateException("LaTeX took too long");
                }
                Path pdf = dir.resolve("resume.pdf");
                if (process.exitValue() != 0 || !Files.isRegularFile(pdf)) {
                    String errors = new String(Files.readAllBytes(log), StandardCharsets.UTF_8).lines()
                            .filter(l -> l.startsWith("error:")).limit(5).collect(Collectors.joining(" "));
                    throw new IllegalArgumentException("LaTeX did not compile. " + errors);
                }
                return Files.readAllBytes(pdf);
            } finally {
                FileSystemUtils.deleteRecursively(dir);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("LaTeX was interrupted", e);
        }
    }
}
