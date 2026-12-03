package com.edimonitor.model;

import java.util.List;

/** A parsed X12 interchange (ISA ... IEA). */
public record Interchange(String source, String sender, String receiver, String controlNumber,
                          List<Segment> segments, List<String> parseErrors) {
    public boolean parsedOk() { return parseErrors.isEmpty(); }
}
