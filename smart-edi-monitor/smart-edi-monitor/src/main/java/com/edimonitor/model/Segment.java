package com.edimonitor.model;

import java.util.List;

/** One X12 segment, e.g. ST*837*0001~  ->  id="ST", elements=["837","0001"]. */
public record Segment(String id, List<String> elements) {
    /** 1-based element access (ISA13 -> get(13)); returns "" when absent. */
    public String get(int index) {
        return index >= 1 && index <= elements.size() ? elements.get(index - 1) : "";
    }
}
