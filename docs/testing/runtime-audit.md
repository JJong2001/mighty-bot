# Runtime audit: archived Full

Source: d0c1fa9 archived Full JUnit XML (not a new run). Counts below are engine XML; Full also invokes bridge checks. Time is recorded XML testcase time and includes the work triggered by that case, not profiler CPU time.

- Full wall: 1 h 49 min 13 s (6,553 s); engine 1,890 testcase times sum to 6,453.263 s. The ~100 s residual is **not** a Gradle startup measurement. It includes non-testcase work, potential bridge work and timing boundaries.
- Top 30 total 6,152.652 s (95.34% of all engine testcase seconds). The five heaviest total 5,476.960 s (84.87%) and are already in Slow. Grouping lets daily users avoid them; it does not reduce unchanged Full.
- The leading paired-sampling stress directly runs 100 kitties × 10 opponent allocations × two contracts through preparation/play, preserving the first-ten prefix. Repeated first-ten reads use the cache; eliminating those reads is not a material speedup. A scripted score test can cover uncertainty math, not the live ordering reversal. The 100-trump and 40-round tests are separate end-to-end workload (both live inside the same class); 20-round match exercises the session boundary, and the fixed-discard NT upgrade covers a different preparation comparison.
- No default concurrency change recommended. Parallel Gradle forks distribute classes, not the two integration methods within the same class. Single-case dominance and bidding's 30-second cap make runtime-sensitive choices risky under CPU competition. Static caches are process-local, so sharding can add duplicated warmup. A separate opt-in runner would have to isolate the timed bidding and live strategic/match classes, compare exact verdicts/membership, and measure several fresh serial and parallel runs before promotion. Candidate parallel pools start with deterministic rules, inference, direct play and fixture tests that do not invoke time-budgeted planners; these are mostly the cheap tail, so don't expect a large Full reduction.
- Keep archived wall and testcase numbers distinct. Rank 14 was the current archive's old exact-discard compatibility snapshot; its archived cost does not establish it is available/live on future commits. Other names also reflect archived assertions, including subsequently narrowed assertions. No Full membership or concurrency default was changed.


## One-command preflight

Run ./gradlew testPreflight (gradlew.bat testPreflight on Windows) from engine. It runs the smoke set and two deterministic paired-score math checks in one worker, with no repeated execution of the same test. It is an alternative to separately invoking smoke and those controls, not a replacement for Regression or Full. Keep using the Gradle daemon for repeat local commands. Do not run separate real-budget strategic suites concurrently to try to accelerate Full. On this checkout with warm compilation and daemon, the focused run passed 25/25, 0.246 s summed XML suite time, 2 s Gradle wall. No Full rerun was performed.
## Top 30 archived executions

Groups use current filter semantics for these names; repeated parameter display names are kept as separate measured executions. English aliases are given for the first three localized names so they can be found.

| Rank | Seconds | Group | Class | Case / invocation |
|---:|---:|---|---|---|
| 1 | 2250.470 | Slow | mighty.ai.bidding.RuleBiddingPolicyTest | comparesMoreDealsForUncertainBids |
| 2 | 1671.257 | Slow | mighty.application.round.StrategicRoundIntegrationTest | strategicPoliciesCompleteAllTrumpCandidates |
| 3 | 785.958 | Slow | mighty.application.round.StrategicRoundIntegrationTest | strategicAuctionToFinalScore |
| 4 | 395.008 | Slow | mighty.ai.preparation.NoTrumpUpgradeTest | comparesSeventeenNoTrumpAfterFifteenAwardWithFixedDiscards() |
| 5 | 374.267 | Slow | mighty.application.match.MatchSessionTest | currentUiSessionCompletesTwentyRoundsAndRecordsCurrentEngine() |
| 6 | 72.037 | Slow | mighty.ai.bidding.RuleBiddingPolicyTest | [2] "17", "HQ", "0" |
| 7 | 69.279 | Slow | mighty.ai.bidding.RuleBiddingPolicyTest | [1] "SK SQ CA CK C4 C2 JK H2 H3 D5", "DIAMOND", "17", "NO_TRUMP" |
| 8 | 64.397 | Slow | mighty.ai.bidding.RuleBiddingPolicyTest | [1] "16", "H3", "0" |
| 9 | 54.585 | Regression | mighty.ai.preparation.PreparationPlannerContractChoiceTest | [3] "SA SK S5 S3 D10 HA HK H3 H2 CK", "15", "NO_TRUMP" |
| 10 | 54.165 | Slow | mighty.ai.bidding.RuleBiddingPolicyTest | [3] "DA HA HK H10 H7 H4 H2 C4 S5 S2", "DIAMOND", "18", "HEART" |
| 11 | 43.310 | Regression | mighty.ai.preparation.PreparationPlannerContractChoiceTest | [2] "SK S3 HJ H10 H9 CA CK CJ C2 JK", "15", "NO_TRUMP" |
| 12 | 30.022 | Slow | mighty.ai.bidding.RuleBiddingPolicyTest | [1] "SA S2 SJ DJ DQ DK DA CA CQ H10", "NO_TRUMP", "17", "HEART", "17" |
| 13 | 29.924 | Slow | mighty.ai.bidding.RuleBiddingPolicyTest | measuresSameSuitCompetitionUsingPublicBidAndActualFriendInEachDeal() |
| 14 | 28.582 | Regression | mighty.ai.preparation.DiscardRefactorCompatibilityTest | [16] "HEART&#124;16&#124;H5 H7 H8 H10 HJ HQ DA DK C4 C6 CQ CK JK&#124;1&#124;6d55e82adb5bdd6bdd7a13052a0a24ed7df43b45fe1288e7da9dbf3efeddd95e" |
| 15 | 22.967 | Regression | mighty.ai.play.EngineUpdateReplayTest | pairedTumbleDealsAcrossPartnerPositions() |
| 16 | 19.849 | Slow | mighty.ai.bidding.RuleBiddingPolicyTest | [4] "JK SK S5 S3 D10 HA HK HQ H2 CK", "17", "18", "NO_TRUMP" |
| 17 | 19.613 | Regression | mighty.ai.play.HonorGambleTest | recommendsInsuredHonorsInDifficultConvertedContract() |
| 18 | 17.688 | Slow | mighty.ai.bidding.RuleBiddingPolicyTest | [2] "SA JK DA DK D4 D2 H2 H3 C2 S5", "CLUB", "18", "NO_TRUMP" |
| 19 | 16.563 | Regression | mighty.ai.preparation.DiscardPlanExplorerTest | [2] "DA DQ CJ CA DJ DK S5 SA D4 C6 D7 CQ D6", "HEART", "16", "NO_TRUMP" |
| 20 | 14.798 | Regression | mighty.ai.bidding.FirstBidPolicyTest | currentPreparationAndPlaySeparateSuitRetentionFromNaturalNoTrump() |
| 21 | 14.636 | Regression | mighty.ai.play.TumbleNoTrumpPlayTest | completesTenTricksAcrossDifferentPartnerPositionsAndDefenderHoldings() |
| 22 | 12.818 | Slow | mighty.ai.play.TumbleRetainedAceReplayTest | [1] 6 |
| 23 | 12.634 | Slow | mighty.ai.play.TumbleRetainedAceReplayTest | [2] 7 |
| 24 | 12.488 | Slow | mighty.ai.play.TumbleRetainedAceReplayTest | [2] 7 |
| 25 | 11.892 | Regression | mighty.ai.bidding.AuctionContinuationTest | interruptedRebidComparisonKeepsCompletedFifteenNoTrump() |
| 26 | 11.882 | Slow | mighty.ai.play.TumbleRetainedAceReplayTest | [1] 6 |
| 27 | 11.793 | Slow | mighty.ai.play.TumbleRetainedAceReplayTest | comparesThreeLegalContinuationsAfterTheSamePublicPrefix() |
| 28 | 11.431 | Slow | mighty.ai.bidding.RuleBiddingPolicyTest | [2] "SA H2 H4 H6 HQ HK DA D5 C9 S3", "HEART", "17", "DIAMOND", "18" |
| 29 | 10.033 | Regression | mighty.ai.preparation.JokerCallDiscardTest | keepsGunWhenMightyFriendLeavesJokerOutside() |
| 30 | 8.306 | Regression | mighty.ai.preparation.JokerCallDiscardTest | keepsExistingDiscardsWhenJokerIsTheFriend() |
