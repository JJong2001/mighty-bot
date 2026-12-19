# Mighty final-audit handoff: bounded engine changes only

This report only lists cases the test audit actually confirmed in the current engine. Do not use it to classify every remaining red row as an engine bug. Current verified command (from engine): `gradlew.bat testKnownEngineIssues --offline`. All eight selected tests reproduced a failure on this unchanged engine. Keep their assertions until corrected.

| Original CSV line | Reproduction | Expected behavior and observed difference |
|---|---|---|
| 10 | BiddingExamplesTest.opensAtFifteenNoTrumpWithTheDevelopableSpadeHand | Adjudicated B01 exact initial hand: open 15NT, not the observed 15♠. |
| 48 | MightyDrawJokerPlayTest.takesWithJokerAndReturnsTheVisibleRequest | An unambiguous visible request calls for ♦7, not ♦3; preserve high-return priority on the request branch. |
| 65 | PlayFeedbackRegressionTest.supportsOpeningWithWaterRuffBeforeMighty | Adjudicated B12: use the low trump ruff before consuming Mighty in this opening position. |
| 70 | RoleFeedbackTest.oppositionRuffsWhenTheVisiblePartnerCardCannotWinThenAttacksDiamonds | Adjudicated B2-01: use ♠2 to ruff, then continue in diamonds if it wins. Engine discards ♦6; separately replayed winning ruff gives a club lead. Both deviations are one original row. |
| 75 | RoleStrategyUpdateTest.highNoTrumpUsesMightyOnReturnToSixCardAceTenPrimary | Adjudicated B09: the sole suit needing development uses Mighty to secure the return; engine chooses ♦10. Scope to this return and its public control context. |
| 79 | SupportFlowTest.jokerRecoveryReadsDeclarersFreeDiscardInsteadOfOldPrimary | Distinct legal history signals a free-discard diamond return. Expected ♦4, engine returns ♦3. |
| 108 | ReportedPreparationRegressionTest.structurallySupportsTheSeventeenSpadeRouteAfterAShortSideWinner | Adjudicated B07: generate the taught 17♠ / Mighty-friend / ♥K route. The candidate is absent; this does not demand a 20♠ selection. |
| 109 | StrategicRoundIntegrationTest.publishesOnlyActualContractChanges | After a legal prepared 20-suit → 20NT change, choosing the friend must not use the stale plan. This case still throws. |

Keep #98 as a separate engine investigation: B05 agrees on 15♦ rather than an unsupported upgrade, but wall-clock dependent executions have produced both 15♦ and 17♦. It is not counted in the eight independently reverified above and should get controlled-budget paired diagnosis. The withdrawn forced 20♥ fixture (#78) is not an engine issue.

## How to use the row ledger

`final-failure-disposition.csv` preserves the physical CSV row ID (2–109) from the archived `restructure-full-failures.csv`, plus original namespace, source method, display, reason and current action status. Its A–F labels are the current audit taxonomy and are not the previous A–H codes. Read the status as well as the class: B/E can still need a replacement; F can still require replay or evidence before a human question. Non-A rows are not exemptions; don't mark broad regression as passed.

Every original display-collision execution is separately indexed. The duplicated NO_TRUMP labels in play regression describe different methods; the Tumble retained-Ace duplicated "[1] 6" rows have the same prepare-stack method but distinct test callers. Other collisions are separated by method and/or parameter index and original row, not discarded or marked equivalent solely because their printed names match.

Verification in this pass used exact selected tests and the unchanged archived Full XML. Broad Regression/Full were not rerun. New reports do not replace the historical 108-failure archive or imply a latest total failure count.
