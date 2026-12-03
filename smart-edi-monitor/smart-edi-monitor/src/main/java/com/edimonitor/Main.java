package com.edimonitor;

import com.edimonitor.model.Alert;
import com.edimonitor.monitor.*;
import com.edimonitor.sample.SampleGenerator;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Usage:
 *   java -cp out com.edimonitor.Main                -> demo using the ./samples folder
 *   java -cp out com.edimonitor.Main file1 dir2 ... -> monitor the given EDI files / folders
 */
public class Main {

    public static void main(String[] args) throws IOException {
        MonitoringEngine engine = new MonitoringEngine(MonitorConfig.defaults());
        Instant clock = Instant.now();

        List<Path> files = new ArrayList<>();
        if (args.length == 0) {
            warmUp(engine, clock);
            collect(Path.of("samples"), files);
        } else {
            for (String a : args) collect(Path.of(a), files);
        }
        if (files.isEmpty()) {
            System.out.println("No EDI files found. Run SampleGenerator or pass file paths.");
            return;
        }

        for (Path f : files) {
            String raw = Files.readString(f);
            ProcessingResult r = engine.process(raw, f.getFileName().toString(), clock);
            System.out.printf("%n> %s  (%d transaction(s))%n", f.getFileName(), r.transactions().size());
            r.alerts().forEach(a -> System.out.println("    " + a));
            if (r.alerts().isEmpty()) System.out.println("    OK - no alerts");
        }

        // Simulated clock: look 3 hours ahead to surface acknowledgments that never arrived.
        Instant later = clock.plus(Duration.ofHours(3));
        List<Alert> breaches = engine.checkSlaBreaches(later);
        System.out.println("\n> SLA check at +3h");
        breaches.forEach(a -> System.out.println("    " + a));
        if (breaches.isEmpty()) System.out.println("    OK - all transactions acknowledged");

        System.out.println(Dashboard.render(engine));
    }

    /** Feeds 8 normal claims (3-6 lines each) plus their acks so size-anomaly detection has a baseline. */
    private static void warmUp(MonitoringEngine engine, Instant clock) {
        for (int i = 1; i <= 8; i++) {
            engine.process(SampleGenerator.build837("CLINIC_A", "PAYER_X", 1000 + i, 3 + (i % 4)),
                    "baseline_" + i, clock);
            engine.process(SampleGenerator.build999("PAYER_X", "CLINIC_A", 8000 + i, 1000 + i, true),
                    "baseline_ack_" + i, clock);
        }
        System.out.println("Warm-up: processed 8 baseline claims with acknowledgments.");
    }

    private static void collect(Path p, List<Path> out) throws IOException {
        if (Files.isDirectory(p)) {
            try (Stream<Path> s = Files.list(p)) {
                s.filter(x -> x.toString().endsWith(".edi")).sorted().forEach(out::add);
            }
        } else if (Files.exists(p)) {
            out.add(p);
        }
    }
}
