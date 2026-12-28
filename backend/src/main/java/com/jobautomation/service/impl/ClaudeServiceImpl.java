package com.jobautomation.service.impl;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import com.jobautomation.service.ClaudeService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Runs "claude -p". The prompt goes in through standard input, so quoting and length limits never matter. */
@Service
public class ClaudeServiceImpl implements ClaudeService {

    private static final Logger log = LoggerFactory.getLogger(ClaudeServiceImpl.class);

    private final Path agentDir;
    private final JsonMapper json;

    public ClaudeServiceImpl(@Value("${app.agent-dir}") String agentDir, JsonMapper json) {
        this.agentDir = Path.of(agentDir);
        this.json = json;
    }

    @Override
    public String ask(String agent, String prompt) {
        long start = System.nanoTime();
        log.info("agent {} started ({} characters in)", agent, prompt.length()); // never the text itself
        try {
            // Output goes to files, so a long reply can't fill a pipe and freeze the program.
            Path out = Files.createTempFile("agent", ".out");
            Path err = Files.createTempFile("agent", ".err");
            try {
                List<String> command = new ArrayList<>(List.of("claude", "-p", "--agent", agent, "--output-format", "json"));
                if ("research".equals(agent)) {
                    // The only agent that goes on the web, and never to the sites this app stays away from.
                    command.addAll(List.of("--allowedTools", "WebSearch", "WebFetch", "--disallowedTools",
                            "WebFetch(domain:linkedin.com)", "WebFetch(domain:www.linkedin.com)",
                            "WebFetch(domain:indeed.com)", "WebFetch(domain:www.indeed.com)",
                            "WebFetch(domain:naukri.com)", "WebFetch(domain:www.naukri.com)"));
                }
                Process process = new ProcessBuilder(command)
                        .directory(agentDir.toFile())
                        .redirectOutput(out.toFile())
                        .redirectError(err.toFile())
                        .start();
                try (OutputStream in = process.getOutputStream()) {
                    in.write(prompt.getBytes(StandardCharsets.UTF_8));
                }
                if (!process.waitFor(5, TimeUnit.MINUTES)) {
                    process.destroyForcibly();
                    throw new IllegalStateException(agent + " timed out");
                }
                String reply = read(agent, process.exitValue(), Files.readString(out), Files.readString(err));
                log.info("agent {} answered in {} s", agent, (System.nanoTime() - start) / 1_000_000_000);
                return reply;
            } finally {
                Files.deleteIfExists(out);
                Files.deleteIfExists(err);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(agent + " was interrupted", e);
        }
    }

    private String read(String agent, int code, String out, String err) {
        JsonNode reply;
        try {
            reply = json.readTree(out);
        } catch (RuntimeException e) {
            throw new IllegalStateException(cut(agent + " exited " + code + ": " + (err.isBlank() ? out : err)));
        }
        if (code != 0 || reply.path("is_error").asBoolean(false)) {
            throw new IllegalStateException(cut(agent + " failed: " + reply.path("result").asString(err)));
        }
        // A denied tool means a half-done answer.
        if (reply.path("permission_denials").size() > 0) {
            throw new IllegalStateException(agent + ": tool permission denied");
        }
        return reply.path("result").asString("");
    }

    private static String cut(String text) {
        return text.length() > 500 ? text.substring(0, 500) : text;
    }
}
