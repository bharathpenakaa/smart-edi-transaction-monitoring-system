package com.edimonitor.monitor;

import com.edimonitor.model.*;

import java.util.Map;
import java.util.TreeMap;

/** Plain-text summary of what the engine has seen. */
public final class Dashboard {
    private Dashboard() { }

    public static String render(MonitoringEngine engine) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n==================== EDI MONITORING DASHBOARD ====================\n");

        Map<String, int[]> byType = new TreeMap<>();
        for (EdiTransaction t : engine.transactions()) {
            int[] c = byType.computeIfAbsent(t.type(), k -> new int[2]);
            c[0]++;
            if (t.status() == TransactionStatus.REJECTED) c[1]++;
        }
        sb.append("\nTransactions by type\n");
        sb.append(String.format("  %-8s %8s %10s%n", "Type", "Total", "Rejected"));
        byType.forEach((k, v) -> sb.append(String.format("  %-8s %8d %10d%n", k, v[0], v[1])));

        sb.append("\nTrading partners\n");
        sb.append(String.format("  %-12s %8s %10s %10s%n", "Partner", "Total", "Rejected", "Error %"));
        engine.partnerCounts().forEach((p, c) ->
                sb.append(String.format("  %-12s %8d %10d %9.0f%%%n", p, c[0], c[1], 100.0 * c[1] / c[0])));

        int[] sev = new int[Severity.values().length];
        for (Alert a : engine.alerts()) sev[a.severity().ordinal()]++;
        sb.append("\nAlerts: HIGH=").append(sev[Severity.HIGH.ordinal()])
          .append("  MEDIUM=").append(sev[Severity.MEDIUM.ordinal()])
          .append("  LOW=").append(sev[Severity.LOW.ordinal()]).append('\n');

        sb.append("Pending acknowledgments: ").append(engine.pendingAcknowledgments().size()).append('\n');
        sb.append("==================================================================\n");
        return sb.toString();
    }
}
