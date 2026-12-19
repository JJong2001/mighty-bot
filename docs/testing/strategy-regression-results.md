# Mighty test restructuring verification

Test source for the measured Full: `d0c1fa9`. Parallel work on engine production code is out of scope. JVM: Windows JDK 17. The comparison is between observed runs, not a matched performance benchmark.

| Verification | Before (406a58d) | After |
|---|---:|---:|
| Java test declarations in engine/test | 1,552 | 1,541 (original merged 46bf827: 1,550) |
| Full JUnit executions | 1,976 | 1,890 |
| Full passed / assertion / error | 1,790 / 184 / 2 | 1,782 / 107 / 1 |
| Full wall time | 1h 41m 29s | 1h 49m 13s |
| Broad Regression wall time | 8m 29s | 9m 17s |
| Daily Smoke | — | 23/23, 3s |
| Daily Core after separating one variable case | — | 212/212; standalone daily command verified separately |
| Bridge decision-status and policy parity | passed | passed |

The original measured merged run 46bf827 had 1,970 executions, 1,776 passed, 192 assertion failures and 2 exceptions. It took 1h 06m 41s and did not complete an equivalent long-workload path. No speedup for Full or broad Regression is claimed; the numbers above show they took longer despite fewer executions. Earlier focused duplicate work reduced one measured pair of opening-prefix checks from about 109 seconds to about 26, while still comparing the original legal candidates. Core provides a faster daily path without weakening checks that it runs.

## Changes

- At 829a994, physically removed **12** snapshot-only declarations and **86** invocations (60 play characterization, eight ally-support, eight point-support, eight board, two sampled-preparation). Five obsolete fixtures removed. One mixed Board test was rewritten; hidden-hand and live/sampled ordering checks remain. No retired suites were moved into Slow.
- Preceding work retained a single copy of the D7-to-D3 scenario, retired three superseded preparation checks after existing covering tests were identified, and removed 14 repeated policy calls in six classes without discarding meaningful boundaries. These are separate from 829a994, not extra deductions from the measured net 86.
- Six existing test assertions were strengthened with deliberately wrong choices or settlement values. All six probes proved that their exact assertion rejects the bad result. The probe helper adds no JUnit test declaration. See [strategy IDs and fault probes](strategy-regression-gates.md).
- Declaration counts are source annotations; executed counts include parameterization/dynamic rows. A renamed or split test is not counted as a new strategy just for having a new name.

## What does the 108 mean?

[Exact failing executions with historical cross-references](restructure-full-failures.csv). This is measured evidence, not a baseline exemption file. The previous 194-row audit stays in [failure-audit.csv](failure-audit.csv).

| Classification | Executions |
|---|---:|
| Independently replayed engine handoff | 4 |
| Clock/budget-sensitive ledger decision observed to vary | 1 |
| Requires strategy interpretation, not a confirmed engine bug | 76 |
| Prior fixture/expectation audit still needs a reviewed rewrite | 14 |
| Colliding JUnit display identity, not paired silently | 11 |
| Additional unmatched or unadjudicated | 2 |

Compared with 406a58d: 94 unique IDs still fail and two recovered. No uniquely matched former pass became a failure; three added/renamed failure IDs need interpretation (two split bidding examples and one explicit missing 17-spade candidate assertion). Eight collision groups contain the 11 failing executions and are not individual matches. A lower failure count is not proof that the engine improved: most of the drop came from deleting old-choice snapshots. The broader regression still has 84 failures in 1,836 executions, plus two passing bidding controls; it is **not** green.

## Commands and engine handoff

From `engine`: `gradlew.bat testSmoke testCore --offline` is the clean daily check. `testRegression` remains the wider supporting check; `testFull --continue` remains the raw pre-merge run. `testVariableLedger` replays the named 17NT live-ledger selection which failed in the earlier Core run but passed in both Full and its isolated run. Only that method is excluded from Core; it is still exercised in Regression and Full. Put it back in Core when the time-bounded decision is stabilized or backed by a deterministic strategy oracle. Do not replace its expected choice with the current output.

`gradlew.bat testKnownEngineIssues --continue --offline` preserves and reproduces these four failures (as of this branch, all four fail):
1. `MightyDrawJokerPlayTest.takesWithJokerAndReturnsTheVisibleRequest`: visible ♦ request returns ♦3 instead of ♦7.
2. `SupportFlowTest.jokerRecoveryReadsDeclarersFreeDiscardInsteadOfOldPrimary`: revealed free-discard request returns ♦3 instead of ♦4; same high-return family, distinct public history.
3. `ReportedPreparationRegressionTest.structurallySupportsTheSeventeenSpadeRouteAfterAShortSideWinner`: user-approved 17♠ / Mighty friend / ♥K route absent; compare candidate creation before final prices.
4. `StrategicRoundIntegrationTest.publishesOnlyActualContractChanges`: legal prepared 20-suit to 20NT transition leaves a stale plan; friend selection throws instead of proceeding.

When engine fixes land, verify the same tests pass and remove the separate reproduction label/selector. Do not mark them passed while they are red. B11/B13 legal reconstructed variants are not confirmations of the original invalid no-friend examples. No-trump concealment with no return and opposition split protection inferred from public discards remain coverage gaps, not silently marked as protected.

## Future update preflight with pinned results

From the repository root, run PowerShell 7:
```powershell
./docs/testing/tools/Compare-JUnit.ps1 -Results <fresh-xml-dir> -PriorResults <reviewed-same-scope-xml-dir> -Output <report-dir> -Revision <current-commit> -PriorRevision <pinned-commit> -NotBeforeUtc <run-start-utc> -EnforceBaseline
```

This exits nonzero for newly added/renamed red rows, a pass-to-fail or changed failure message, missing rows, newly skipped rows, or ambiguous red collision groups. Ordinary unchanged red rows remain red in XML and are reported as still failing; the gate is separate from the raw test exit. It does not approve lost coverage or refresh the pinned baseline automatically. Compare the same suite configuration. For an intentional suite change, review the delta first and pin it explicitly; never apply this red-baseline gate as a substitute for the Core zero-failure command. Synthetic XML proved unchanged known failure, recovered failure, newly added failure, changed failure, missing coverage, and collision outcomes.
