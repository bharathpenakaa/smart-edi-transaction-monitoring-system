package com.edimonitor.model;

import java.time.Instant;

/** A monitoring alert raised by one of the engine's rules. */
public record Alert(Instant raisedAt, Severity severity, String rule, String partner, String message) {
    @Override
    public String toString() {
        return String.format("[%-6s] %-22s partner=%-10s %s", severity, rule, partner, message);
    }
}
