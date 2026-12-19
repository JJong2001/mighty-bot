# Test execution and merge review (Mighty)

## Work split and merge points

- Shared ancestor for this test-only branch: bot-improvements `46bf827`.
- Start of this explicitly separated handoff/execution phase: `82968b7`. Use the incremental patch if the earlier test fixes through that commit have already been applied. Use the consolidated patch only if integrating from the shared ancestor. Neither patch changes the production engine.
- This phase owns the archived 108 red executions, documented engine reproductions, shared test execution settings and XML comparison tools. The other review owns passed-test expectations, gameplay examples and duplicate calls in its own set. Do not copy those assertions over one another by directory. Compare per file and per method where the two sets share a Java test class.
- Keep integration unpushed until scope differences are reviewed. During the combined run pin the merged revision in the result metadata. Classnames/display names must be compared within the same Gradle task/scope; never diff Core XML against Full XML.

## Archived 108: disposition and evidence

The row-level [ledger](final-failure-disposition.csv) is the audit output, not a suppression list. The original XML archive had 108 red executions.

| Final audit disposition | Rows | Difference between classification and actual work |
|---|---:|---|
| A | 12 | 11 actionable reproductions, plus row #98 timing-sensitive investigation, not counted in the confirmed 11 |
| B | 18 | Incorrect or unrepresentative prior oracle repaired and targeted passing evidence |
| C | 1 | Invalid strategic value: forced full-hearts fixture removed; its no-trump sibling stays |
| D | 1 | Proven exact first-bid duplicate removed; retained test still protects the original expectation, regardless of current engine status |
| E | 10 | Rewritten as an invariant or a set of strategically equivalent choices; targeted passing evidence |
| F | 66 | Not signed off; evidence includes unresolved legal strategy decisions and comparisons still needed before asking. Do not treat these as confirmed defects, remove them, or declare them green. |

The 28 repaired B/E rows were observed passing in targeted runs. There was no latest Full run, so there is no new authoritative whole-suite failure total. [Engine handoff](final-engine-handoff.md) gives the 11 confirmed cases as specific independently invocable commands; different assertions within one row are not extra defects. Time-sensitive row #98 has its own investigation instructions.

## Time and recommended routine

Run from `engine` using JDK 17:

- `gradlew.bat testPreflight --offline`: smoke + two deterministic paired-score checks in one worker, verified 25/25 in a warm 2-second Gradle run.
- `gradlew.bat testCore --offline`: daily critical rules and strategy guards. The earlier scoped run established 212/212; this is not a claim about the newly combined branch.
- `gradlew.bat testRegression --offline`: broader execution with Slow and experimental checks excluded. The latest archived broad run took 9:17 and remained red. Its two deterministic bidding controls still run.
- `gradlew.bat testSlow --offline`: expensive time-budgeted bids and strategic integration. Keep its workload isolated; don't partition by method inside long simulation loops or run concurrent Gradle workers against the same CPU without a controlled experiment.
- `gradlew.bat testFull --continue --offline`: raw full coverage and bridge checks when ready to integrate, not each edit. Known engine tests remain visible. No changes were made to Full membership or default concurrency in this phase.

See [top-30 table](runtime-audit.md). The five dominant cases are already Slow and account for about 85% of archived testcase time. XML plus residual wall time does not justify attributing the bottleneck to Gradle startup. A concrete reduction already measured on the formerly failing retained-Ace replay class: the five archived invocations summed to about 61.6s, while the rebuilt class ran the five legal continuation checks in 1.49s summed XML (no repeated dynamic preparation of the same public prefix). This is a scoped before/after, not an end-to-end Full benchmark. Leave default JVM forks serial for real-budget strategic tests; a verified deterministic-only job on independent compute is the safe candidate for future parallelism.

## Automatic XML drift and recovery protection

Run in PowerShell 7 from the repository root after a fresh execution. Supply the start timestamp captured immediately before the corresponding Gradle run, and the archived XML of the exact same task/scope:

```powershell
$opt = @{
  Results = 'path/to/current-xml'
  PriorResults = 'path/to/pinned-xml'
  Output = 'engine/build/regression-delta'
  Revision = '<current commit>'
  PriorRevision = '<pinned baseline commit>'
  NotBeforeUtc = '<current run started UTC>'
  SuiteId = 'engine-full'
  RecoveryLedger = 'engine/build/engine-full-recoveries.json'
  EnforceBaseline = $true
}
./docs/testing/tools/Compare-JUnit.ps1 @opt
```

- `runs.csv` preserves all statuses; `delta.csv` includes a backwards-compatible `comparison` column plus the precise `event`. `summary.json` counts both; `gate-blockers.csv` is written for enforcing runs.
- Blockers: `NEW_FAILURE`, `ADDED_FAILURE`, `CHANGED_FAILURE`, `REGRESSION_AFTER_RECOVERY`, `MISSING`, `NEWLY_SKIPPED`, and collisions with failed/changed/missing counts. An unchanged known failure is `SAME_FAILURE` and remains in the raw failed XML. `RECOVERED` and newly added passes are non-blocking.
- Changed failures compare outcome, exception type, message and up to four Mighty stack methods, without source line numbers. This is an evidence fingerprint, not proof of root cause. A disabled test reported as skipped is detected separately; if its runner emits no testcase, it is correctly reported as missing rather than falsely claiming source deletion.
- `-RecordRecoveries` is an explicit write, only after a completed same-scope gate run without blockers. Store the recovery ledger with that suite's baseline artifact in a single-writer workflow. Reuse it on later comparisons: a recorded pass that fails again is a regression even if it matches the original known error. When intentionally re-pinning the baseline to a newer verified run, start that suite's recovery ledger anew; passed rows are already protected by the new baseline. Do not change either baseline or recovery data to hide a regression.
- Historical identical display labels cannot always identify a JUnit invocation uniquely. The tool retains the whole group, refuses to infer a pass-to-fail mapping from ordering, and fails closed on red or changed collisions. Use the hand-audited caller/method mapping in the disposition ledger or publish disambiguated future test-report identities rather than auto-allowing the group.
- Self-test: `./docs/testing/tools/Test-Compare-JUnit.ps1 -Scratch engine/build`. It exercises the seven requested state changes, recovering then regressing on the pinned original red baseline, duplicate display ambiguity, and no overwriting the recovery ledger when a gate blocks. Real archived XML is also verified: d0c1fa9 vs 406a58d, 1,890 cases parsed; 88 same failures, 6 changed failure fingerprints, 2 recovered, 3 added/renamed red IDs, 94 missing/renamed IDs, and 26 collision groups. That old cross-scope cut includes approved cleanups and is informational, not a fresh merge gate.
