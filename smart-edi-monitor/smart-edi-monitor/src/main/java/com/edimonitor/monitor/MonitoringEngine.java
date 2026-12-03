package com.edimonitor.monitor;

import com.edimonitor.model.*;
import com.edimonitor.parser.X12Parser;
import com.edimonitor.util.RunningStats;
import com.edimonitor.validator.EdiValidator;
import com.edimonitor.validator.ValidationIssue;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * Core of the system: parses and validates incoming EDI files, then applies monitoring rules:
 *  1. VALIDATION_ERROR      - envelope / control-number problems
 *  2. DUPLICATE_TRANSACTION - same sender + type + control number seen before
 *  3. SIZE_ANOMALY          - transaction size is a statistical outlier for its type (z-score)
 *  4. PARTNER_ERROR_RATE    - a trading partner's reject ratio is too high
 *  5. ACK_REJECTED          - partner/payer returned a rejecting 999/997
 *  6. ACK_SLA_BREACH        - an 837 never received an acknowledgment within the SLA
 */
public class MonitoringEngine {

    private final MonitorConfig config;
    private final X12Parser parser = new X12Parser();
    private final EdiValidator validator = new EdiValidator();

    private final List<EdiTransaction> allTransactions = new ArrayList<>();
    private final List<Alert> allAlerts = new ArrayList<>();
    private final Set<String> seen = new HashSet<>();
    private final Map<String, RunningStats> sizeStats = new HashMap<>();
    private final Map<String, int[]> partnerCounts = new TreeMap<>();      // [total, rejected]
    private final Map<String, EdiTransaction> pendingAcks = new LinkedHashMap<>();

    public MonitoringEngine(MonitorConfig config) { this.config = config; }

    public ProcessingResult process(String raw, String source, Instant now) {
        List<EdiTransaction> txns = new ArrayList<>();
        List<Alert> alerts = new ArrayList<>();

        Interchange ic = parser.parse(raw, source);
        if (!ic.parsedOk()) {
            for (String e : ic.parseErrors())
                alerts.add(new Alert(now, Severity.HIGH, "PARSE_ERROR", ic.sender(), source + ": " + e));
            return finish(txns, alerts);
        }

        List<ValidationIssue> issues = validator.validate(ic);
        for (ValidationIssue issue : issues) {
            alerts.add(new Alert(now, Severity.HIGH, "VALIDATION_ERROR", ic.sender(),
                    source + ": " + issue.code() + " - " + issue.message()));
        }

        List<Segment> segs = ic.segments();
        Set<String> touchedPartners = new TreeSet<>();

        for (int i = 0; i < segs.size(); i++) {
            if (!segs.get(i).id().equals("ST")) continue;
            Segment st = segs.get(i);
            int end = i;
            while (end < segs.size() && !segs.get(end).id().equals("SE")) end++;
            int size = Math.min(end, segs.size() - 1) - i + 1;

            String type = st.get(1);
            String ctrl = st.get(2);
            boolean rejected = issues.stream()
                    .anyMatch(x -> x.txnControl() == null || x.txnControl().equals(ctrl));

            EdiTransaction t = new EdiTransaction(source, ic.sender(), ic.receiver(), type, ctrl, size,
                    now, rejected ? TransactionStatus.REJECTED : TransactionStatus.ACCEPTED);
            txns.add(t);

            // Rule 2: duplicates
            if (!seen.add(ic.sender() + "|" + type + "|" + ctrl)) {
                alerts.add(new Alert(now, Severity.MEDIUM, "DUPLICATE_TRANSACTION", ic.sender(),
                        source + ": " + type + " control number " + ctrl + " was already received"));
            }

            // Rule 3: size anomaly (statistical)
            RunningStats stats = sizeStats.computeIfAbsent(type, k -> new RunningStats());
            if (stats.count() >= config.minBaseline()) {
                double z = stats.zScore(size);
                if (Math.abs(z) >= config.zThreshold()) {
                    alerts.add(new Alert(now, Severity.MEDIUM, "SIZE_ANOMALY", ic.sender(),
                            String.format("%s: %s %s has %d segments (baseline mean %.1f, z=%.1f)",
                                    source, type, ctrl, size, stats.mean(), z)));
                }
            }
            stats.add(size);

            // Partner counters
            int[] c = partnerCounts.computeIfAbsent(ic.sender(), k -> new int[2]);
            c[0]++;
            if (rejected) c[1]++;
            touchedPartners.add(ic.sender());

            // Track claims awaiting acknowledgment
            if (type.equals("837") && !rejected) pendingAcks.put(t.key(), t);

            // Acknowledgment handling (999 / 997)
            if (type.equals("999") || type.equals("997")) {
                handleAcknowledgment(segs.subList(i, Math.min(end + 1, segs.size())), ic, source, now, alerts);
            }
            i = end;
        }

        // Rule 4: partner error rate
        for (String partner : touchedPartners) {
            int[] c = partnerCounts.get(partner);
            double rate = (double) c[1] / c[0];
            if (c[0] >= config.minPartnerSamples() && rate >= config.errorRateThreshold()) {
                alerts.add(new Alert(now, Severity.HIGH, "PARTNER_ERROR_RATE", partner,
                        String.format("%d of %d transactions rejected (%.0f%%)", c[1], c[0], rate * 100)));
            }
        }
        return finish(txns, alerts);
    }

    private void handleAcknowledgment(List<Segment> txn, Interchange ic, String source, Instant now,
                                      List<Alert> alerts) {
        String originalKey = null;
        for (Segment s : txn) {
            if (s.id().equals("AK2")) {
                // ack's receiver is the original sender
                originalKey = ic.receiver() + "|" + s.get(2);
                pendingAcks.remove(originalKey);
            } else if ((s.id().equals("IK5") || s.id().equals("AK5")) && originalKey != null) {
                String code = s.get(1);
                if (code.equals("R") || code.equals("E")) {
                    alerts.add(new Alert(now, code.equals("R") ? Severity.HIGH : Severity.MEDIUM,
                            "ACK_REJECTED", ic.receiver(),
                            source + ": acknowledgment " + (code.equals("R") ? "rejected" : "accepted with errors")
                                    + " transaction " + originalKey.substring(originalKey.indexOf('|') + 1)));
                }
                originalKey = null;
            }
        }
    }

    /** Rule 6: call periodically (or with a simulated clock) to find unacknowledged transactions. */
    public List<Alert> checkSlaBreaches(Instant now) {
        List<Alert> breaches = new ArrayList<>();
        for (EdiTransaction t : pendingAcks.values()) {
            Duration waited = Duration.between(t.receivedAt(), now);
            if (waited.compareTo(config.ackSla()) > 0) {
                breaches.add(new Alert(now, Severity.HIGH, "ACK_SLA_BREACH", t.sender(),
                        String.format("%s %s (%s) has no acknowledgment after %d min (SLA %d min)",
                                t.type(), t.controlNumber(), t.source(), waited.toMinutes(),
                                config.ackSla().toMinutes())));
            }
        }
        allAlerts.addAll(breaches);
        return breaches;
    }

    private ProcessingResult finish(List<EdiTransaction> txns, List<Alert> alerts) {
        allTransactions.addAll(txns);
        allAlerts.addAll(alerts);
        return new ProcessingResult(txns, alerts);
    }

    public List<EdiTransaction> transactions() { return Collections.unmodifiableList(allTransactions); }
    public List<Alert> alerts() { return Collections.unmodifiableList(allAlerts); }
    public Map<String, int[]> partnerCounts() { return Collections.unmodifiableMap(partnerCounts); }
    public Collection<EdiTransaction> pendingAcknowledgments() { return pendingAcks.values(); }
}
