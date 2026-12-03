package com.edimonitor.sample;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Builds syntactically valid (or deliberately broken) X12 test files. */
public final class SampleGenerator {
    private SampleGenerator() { }

    private static String isa(String sender, String receiver, String isaCtrl) {
        return "ISA*00*          *00*          *ZZ*" + String.format("%-15s", sender)
                + "*ZZ*" + String.format("%-15s", receiver)
                + "*261203*1015*^*00501*" + isaCtrl + "*0*P*:~";
    }

    /** Builds an 837 with the given number of service lines. Overrides inject errors (null = correct). */
    public static String build837(String sender, String receiver, int isaCtrlNo, int stCtrlNo, int lines,
                                  Integer seCountOverride, Integer geCountOverride, String ieaCtrlOverride) {
        String isaCtrl = String.format("%09d", isaCtrlNo);
        String grp = String.valueOf(isaCtrlNo);
        String stCtrl = String.format("%04d", stCtrlNo);

        List<String> body = new ArrayList<>();
        body.add("ST*837*" + stCtrl + "*005010X222A1");
        body.add("BHT*0019*00*" + stCtrl + "*20261203*1015*CH");
        body.add("NM1*41*2*" + sender + "*****46*" + sender);
        for (int i = 1; i <= lines; i++) {
            body.add("LX*" + i);
            body.add("SV1*HC:99213*" + (100 + i) + "*UN*1***1");
        }
        int seCount = body.size() + 1;
        body.add("SE*" + (seCountOverride != null ? seCountOverride : seCount) + "*" + stCtrl);

        StringBuilder sb = new StringBuilder(isa(sender, receiver, isaCtrl)).append('\n');
        sb.append("GS*HC*").append(sender).append('*').append(receiver).append("*20261203*1015*")
          .append(grp).append("*X*005010X222A1~\n");
        body.forEach(s -> sb.append(s).append("~\n"));
        sb.append("GE*").append(geCountOverride != null ? geCountOverride : 1).append('*').append(grp).append("~\n");
        sb.append("IEA*1*").append(ieaCtrlOverride != null ? ieaCtrlOverride : isaCtrl).append("~\n");
        return sb.toString();
    }

    public static String build837(String sender, String receiver, int ctrlNo, int lines) {
        return build837(sender, receiver, ctrlNo, ctrlNo, lines, null, null, null);
    }

    /** 999 acknowledging an 837. ackSender is the payer, originalSender is the provider/clearinghouse. */
    public static String build999(String ackSender, String originalSender, int isaCtrlNo, int ackedStCtrlNo,
                                  boolean accepted) {
        String isaCtrl = String.format("%09d", isaCtrlNo);
        String grp = String.valueOf(isaCtrlNo);
        String stCtrl = String.format("%04d", isaCtrlNo % 10000);
        String acked = String.format("%04d", ackedStCtrlNo);
        String code = accepted ? "A" : "R";

        List<String> body = new ArrayList<>();
        body.add("ST*999*" + stCtrl + "*005010X231A1");
        body.add("AK1*HC*" + grp + "*005010X222A1");
        body.add("AK2*837*" + acked + "*005010X222A1");
        body.add("IK5*" + code);
        body.add("AK9*" + code + "*1*1*" + (accepted ? 1 : 0));
        int seCount = body.size() + 1;
        body.add("SE*" + seCount + "*" + stCtrl);

        StringBuilder sb = new StringBuilder(isa(ackSender, originalSender, isaCtrl)).append('\n');
        sb.append("GS*FA*").append(ackSender).append('*').append(originalSender).append("*20261203*1020*")
          .append(grp).append("*X*005010X231A1~\n");
        body.forEach(s -> sb.append(s).append("~\n"));
        sb.append("GE*1*").append(grp).append("~\n");
        sb.append("IEA*1*").append(isaCtrl).append("~\n");
        return sb.toString();
    }

    /** Regenerates the files in the samples/ folder: java -cp out com.edimonitor.sample.SampleGenerator */
    public static void main(String[] args) throws IOException {
        Path dir = Path.of(args.length > 0 ? args[0] : "samples");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("01_837_clinica_valid.edi"),      build837("CLINIC_A", "PAYER_X", 2001, 4));
        Files.writeString(dir.resolve("02_837_clinicb_bad_se.edi"),     build837("CLINIC_B", "PAYER_X", 3001, 3001, 3, 99, null, null));
        Files.writeString(dir.resolve("03_837_clinicb_bad_iea.edi"),    build837("CLINIC_B", "PAYER_X", 3002, 3002, 3, null, null, "000000999"));
        Files.writeString(dir.resolve("04_837_clinicb_bad_ge.edi"),     build837("CLINIC_B", "PAYER_X", 3003, 3003, 3, null, 5, null));
        Files.writeString(dir.resolve("05_837_clinica_duplicate.edi"),  build837("CLINIC_A", "PAYER_X", 2001, 4));
        Files.writeString(dir.resolve("06_837_clinica_huge.edi"),       build837("CLINIC_A", "PAYER_X", 2002, 60));
        Files.writeString(dir.resolve("07_999_ack_for_2001.edi"),       build999("PAYER_X", "CLINIC_A", 9001, 2001, true));
        Files.writeString(dir.resolve("08_999_reject_for_2002.edi"),    build999("PAYER_X", "CLINIC_A", 9002, 2002, false));
        Files.writeString(dir.resolve("09_837_clinica_unacked.edi"),    build837("CLINIC_A", "PAYER_X", 2003, 5));
        System.out.println("Sample files written to " + dir.toAbsolutePath());
    }
}
