package com.edimonitor;

import com.edimonitor.model.Alert;
import com.edimonitor.monitor.*;
import com.edimonitor.sample.SampleGenerator;

import java.time.Duration;
import java.time.Instant;

/** Dependency-free tests. Run: java -cp out:out-test com.edimonitor.SmokeTests */
public class SmokeTests {
    private static int failures = 0;

    private static void check(String name, boolean cond) {
        System.out.println((cond ? "PASS  " : "FAIL  ") + name);
        if (!cond) failures++;
    }

    private static boolean has(ProcessingResult r, String rule) {
        return r.alerts().stream().anyMatch(a -> a.rule().equals(rule));
    }

    public static void main(String[] args) {
        Instant t0 = Instant.parse("2026-12-03T10:00:00Z");

        MonitoringEngine e = new MonitoringEngine(MonitorConfig.defaults());
        check("valid 837 produces no alerts",
                e.process(SampleGenerator.build837("A", "P", 1, 4), "ok", t0).alerts().isEmpty());
        check("duplicate detected",
                has(e.process(SampleGenerator.build837("A", "P", 1, 4), "dup", t0), "DUPLICATE_TRANSACTION"));

        e = new MonitoringEngine(MonitorConfig.defaults());
        check("bad SE count detected",
                has(e.process(SampleGenerator.build837("B", "P", 2, 2, 3, 99, null, null), "x", t0), "VALIDATION_ERROR"));
        check("bad IEA control detected",
                has(e.process(SampleGenerator.build837("B", "P", 3, 3, 3, null, null, "000000777"), "x", t0), "VALIDATION_ERROR"));
        check("partner error rate raised at 3 rejects",
                has(e.process(SampleGenerator.build837("B", "P", 4, 4, 3, null, 9, null), "x", t0), "PARTNER_ERROR_RATE"));

        e = new MonitoringEngine(MonitorConfig.defaults());
        for (int i = 1; i <= 8; i++) e.process(SampleGenerator.build837("A", "P", 100 + i, 3 + i % 4), "b", t0);
        check("size anomaly detected",
                has(e.process(SampleGenerator.build837("A", "P", 200, 80), "big", t0), "SIZE_ANOMALY"));

        e = new MonitoringEngine(MonitorConfig.defaults());
        e.process(SampleGenerator.build837("A", "P", 300, 4), "c", t0);
        check("SLA breach raised after 3h",
                !e.checkSlaBreaches(t0.plus(Duration.ofHours(3))).isEmpty());

        e = new MonitoringEngine(MonitorConfig.defaults());
        e.process(SampleGenerator.build837("A", "P", 301, 4), "c", t0);
        e.process(SampleGenerator.build999("P", "A", 9301, 301, true), "ack", t0);
        check("acknowledged claim has no SLA breach",
                e.checkSlaBreaches(t0.plus(Duration.ofHours(3))).isEmpty());

        e = new MonitoringEngine(MonitorConfig.defaults());
        e.process(SampleGenerator.build837("A", "P", 302, 4), "c", t0);
        check("rejecting 999 raises ACK_REJECTED",
                has(e.process(SampleGenerator.build999("P", "A", 9302, 302, false), "ack", t0), "ACK_REJECTED"));

        check("garbage input yields PARSE_ERROR",
                has(new MonitoringEngine(MonitorConfig.defaults()).process("hello", "junk", t0), "PARSE_ERROR"));

        System.out.println(failures == 0 ? "\nAll tests passed." : "\n" + failures + " test(s) failed.");
        System.exit(failures == 0 ? 0 : 1);
    }
}
