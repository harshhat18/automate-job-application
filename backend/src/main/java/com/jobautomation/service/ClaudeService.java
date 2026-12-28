package com.jobautomation.service;

/** One call to an AI agent. An interface, so tests can use a fake one. */
public interface ClaudeService {

    /** Returns the agent's reply text. */
    String ask(String agent, String prompt);
}
