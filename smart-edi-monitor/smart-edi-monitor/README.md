# Smart EDI Transaction Monitoring System

A simple base project that ingests X12 EDI files (837, 835, 270/271, 276/277, 999 ...), validates their
structure, and raises alerts using rule-based and statistical monitoring. Pure Java 17, no external
dependencies.

## Quick start
```
./build.sh      # compile + run smoke tests   (Windows: build.bat)
./run.sh        # demo using the samples/ folder (Windows: run.bat)
./run.sh my.edi incoming/   # monitor your own files
```
Or with Maven: `mvn package` then `java -cp target/classes com.edimonitor.Main`.

## Architecture
| Package | Responsibility |
|---|---|
| `parser.X12Parser` | Reads delimiters from the ISA segment and splits the file into segments |
| `validator.EdiValidator` | ISA/IEA, GS/GE, ST/SE control numbers and counts; supported transaction sets |
| `monitor.MonitoringEngine` | Applies the monitoring rules below and keeps running state |
| `monitor.Dashboard` | Text summary by transaction type, partner and alert severity |
| `util.RunningStats` | Online mean / std-dev (Welford) used for z-score anomaly detection |
| `sample.SampleGenerator` | Builds valid and deliberately broken 837/999 files for testing |

## Monitoring rules
1. **VALIDATION_ERROR** - envelope, control-number or segment-count mismatch
2. **DUPLICATE_TRANSACTION** - same sender + type + control number received twice
3. **SIZE_ANOMALY** - transaction size is a statistical outlier for its type (|z| >= 3 after 5 samples)
4. **PARTNER_ERROR_RATE** - a trading partner's reject ratio >= 50% (min 3 transactions)
5. **ACK_REJECTED** - a 999/997 rejects (R) or accepts-with-errors (E) an earlier transaction
6. **ACK_SLA_BREACH** - an accepted 837 has no 999 within the SLA (default 2 hours)

Thresholds live in `MonitorConfig`.

## Sample files (`samples/`)
Regenerate with `java -cp out com.edimonitor.sample.SampleGenerator`. The demo triggers every rule:
bad SE count, bad IEA control number, bad GE count, a duplicate, an oversized claim, a rejecting 999,
and an unacknowledged claim.

## Ideas for extension
- Persist transactions in a database (JDBC / JPA) and expose a REST API
- Watch an SFTP/AS2 drop folder with `WatchService`
- Business-level validation (NPI, diagnosis codes, payer rules) per implementation guide
- Email / Slack alert sinks; web dashboard
- Replace z-score with a trained model (Isolation Forest) for richer anomaly detection
