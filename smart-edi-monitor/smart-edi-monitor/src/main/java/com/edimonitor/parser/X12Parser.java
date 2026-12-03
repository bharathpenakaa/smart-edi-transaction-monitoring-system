package com.edimonitor.parser;

import com.edimonitor.model.Interchange;
import com.edimonitor.model.Segment;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Minimal X12 parser. Delimiters are read from the fixed-width (106 char) ISA segment:
 * element separator = char 3, component separator = char 104, segment terminator = char 105.
 */
public class X12Parser {

    public Interchange parse(String raw, String source) {
        List<String> errors = new ArrayList<>();
        String s = raw == null ? "" : raw.stripLeading();

        if (!s.startsWith("ISA")) {
            errors.add("File does not start with an ISA segment");
            return new Interchange(source, "UNKNOWN", "UNKNOWN", "", List.of(), errors);
        }
        if (s.length() < 106) {
            errors.add("ISA segment is shorter than the required 106 characters");
            return new Interchange(source, "UNKNOWN", "UNKNOWN", "", List.of(), errors);
        }

        char elementSep = s.charAt(3);
        char terminator = s.charAt(105);
        String splitter = Pattern.quote(String.valueOf(elementSep));

        List<Segment> segments = new ArrayList<>();
        for (String part : s.split(Pattern.quote(String.valueOf(terminator)))) {
            String text = part.trim();
            if (text.isEmpty()) continue;
            String[] fields = text.split(splitter, -1);
            segments.add(new Segment(fields[0], Arrays.asList(fields).subList(1, fields.length)));
        }

        Segment isa = segments.get(0);
        return new Interchange(source, isa.get(6).trim(), isa.get(8).trim(), isa.get(13).trim(),
                segments, errors);
    }
}
