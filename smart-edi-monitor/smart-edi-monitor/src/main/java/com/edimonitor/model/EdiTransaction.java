package com.edimonitor.model;

import java.time.Instant;

/** One ST..SE transaction set tracked by the monitor. */
public record EdiTransaction(String source, String sender, String receiver, String type,
                             String controlNumber, int segmentCount, Instant receivedAt,
                             TransactionStatus status) {
    public String key() { return sender + "|" + controlNumber; }
}
