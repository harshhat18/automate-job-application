package com.jobautomation.dto;

/** A real person at the company. The email comes from Hunter, never from an agent. */
public record Contact(String name, String position, String email) {
}
