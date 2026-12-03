package com.edimonitor.validator;

import com.edimonitor.model.Interchange;
import com.edimonitor.model.Segment;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Structural (envelope and control-number) validation of an X12 interchange. */
public class EdiValidator {

    private static final Set<String> SUPPORTED_SETS =
            Set.of("837", "835", "270", "271", "276", "277", "278", "834", "999", "997");

    public List<ValidationIssue> validate(Interchange ic) {
        List<ValidationIssue> issues = new ArrayList<>();
        List<Segment> segs = ic.segments();

        Segment isa = segs.get(0);
        Segment iea = null;
        int gsCount = 0;
        for (Segment s : segs) {
            if (s.id().equals("IEA")) iea = s;
            if (s.id().equals("GS")) gsCount++;
        }

        if (iea == null) {
            issues.add(new ValidationIssue("MISSING_IEA", "Interchange has no IEA trailer", null));
        } else {
            if (!isa.get(13).trim().equals(iea.get(2).trim()))
                issues.add(new ValidationIssue("ISA_IEA_CONTROL_MISMATCH",
                        "ISA13=" + isa.get(13).trim() + " but IEA02=" + iea.get(2).trim(), null));
            if (!String.valueOf(gsCount).equals(iea.get(1)))
                issues.add(new ValidationIssue("IEA_GROUP_COUNT",
                        "IEA01=" + iea.get(1) + " but found " + gsCount + " functional group(s)", null));
        }

        String gsCtrl = null;
        int stInGroup = 0;
        Segment st = null;
        int stIndex = -1;

        for (int i = 0; i < segs.size(); i++) {
            Segment s = segs.get(i);
            switch (s.id()) {
                case "GS" -> { gsCtrl = s.get(6); stInGroup = 0; }
                case "GE" -> {
                    if (gsCtrl == null) {
                        issues.add(new ValidationIssue("GE_WITHOUT_GS", "GE found without GS", null));
                    } else {
                        if (!gsCtrl.equals(s.get(2)))
                            issues.add(new ValidationIssue("GS_GE_CONTROL_MISMATCH",
                                    "GS06=" + gsCtrl + " but GE02=" + s.get(2), null));
                        if (!String.valueOf(stInGroup).equals(s.get(1)))
                            issues.add(new ValidationIssue("GE_TRANSACTION_COUNT",
                                    "GE01=" + s.get(1) + " but group holds " + stInGroup + " transaction(s)", null));
                    }
                    gsCtrl = null;
                }
                case "ST" -> {
                    st = s; stIndex = i; stInGroup++;
                    if (!SUPPORTED_SETS.contains(s.get(1)))
                        issues.add(new ValidationIssue("UNSUPPORTED_SET",
                                "Transaction set " + s.get(1) + " is not supported", s.get(2)));
                }
                case "SE" -> {
                    if (st == null) {
                        issues.add(new ValidationIssue("SE_WITHOUT_ST", "SE found without ST", null));
                    } else {
                        int actual = i - stIndex + 1;
                        if (!st.get(2).equals(s.get(2)))
                            issues.add(new ValidationIssue("ST_SE_CONTROL_MISMATCH",
                                    "ST02=" + st.get(2) + " but SE02=" + s.get(2), st.get(2)));
                        if (!String.valueOf(actual).equals(s.get(1)))
                            issues.add(new ValidationIssue("SE_SEGMENT_COUNT",
                                    "SE01=" + s.get(1) + " but transaction has " + actual + " segments", st.get(2)));
                        st = null;
                    }
                }
                default -> { }
            }
        }
        if (st != null)
            issues.add(new ValidationIssue("MISSING_SE", "Transaction " + st.get(2) + " has no SE trailer", st.get(2)));
        return issues;
    }
}
