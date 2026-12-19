# Mighty archived bidding and preparation comparisons, batch 06

This follows 2fadc98. Scope is test code and documentation; no policy source change.
Case IDs are original CSV lines. Pairing controls opponent holdings, kitty and
40-chip starting balances, and actually settles both arms; sign counts are
left-better/tie/right-better. A deal may legally finish early once the outcome
is settled. This is scenario evidence, not a universal recommendation or a
confidence bound. Auction arms use the existing bounded auction continuation,
public before-kitty route, approximate sampled discard preparation and normal
play. For cases with a standing bid, opponent hands were uniformly shuffled,
not conditioned on willingness to make that bid. Preparation arms fix the
explicit tested plan and use normal play. The 99/100 diamonds-hearts swap maps
the hidden deals too, without moving the spade Mighty or the club call card.

| Archive | Left vs right | Pairs | Better/tie/worse | Left minus right chips | Result |
|---|---|---:|---:|---:|---|
| 4 | 16D vs pass over 15D | 16 | 7/3/6 | −1 | Mixed |
| 5 | 16D vs pass over 15D | 16 | 6/2/8 | +27 | Mixed |
| 6 | 16D vs pass over 15D | 16 | 10/1/5 | +112 | Retest with credible rival 15D holdings |
| 7 | 16S vs pass over 15S | 16 | 6/3/7 | −15 | Mixed |
| 9 | 15C vs pass over 13D | 16 | 7/1/8 | +11 | Mixed |
| 11 | Open 15D vs 15S | 16 | 4/12/0 | +64 | Favorable, wider evidence needed |
| 13 | Open 15NT vs 15C with SQ | 16 | 7/0/9 | −41 | Accept a supported 15C or 15NT opening |
| 16 | Open 15NT vs 15C with SK | 16 | 7/0/9 | −31 | Same opening alternatives; response to 15C stays protected |
| 18 | Open 16H vs 15H | 16 | 2/11/3 | −27 | Accept both opening heights in this scenario, preserve K-entry checks |
| 106 | Keep 15NT vs change to 16C after award and before taking kitty | 16 | 10/0/6 | +54 | Separate decision from #16; pending |
| 32 | 18NT SQ friend vs live 20S DA friend | 32 | 13/1/18 | −720 | Different contract and friend; live choice varies |
| 33 | 18NT HQ friend vs live 20NT first-trick friend | 32 | 5/1/26 | −1380 | Different contract and friend; do not extrapolate user answer #31 |
| 99 | 16NT SK friend, all five spades vs live 18S DA friend | 32 | 22/1/9 | +324 | Named-king route with correct burial missing; 20 vs 13 successes |
| 100 | Mirrored 16NT SK friend vs live 16NT first-trick friend | 32 | 18/6/8 | +432 | Same missing route; 20 vs 11 successes |

Additional source-backed probes:
- #12: archive reached 20NT but lacked its exact 18D step. The isolated fresh
  run stopped at 16NT. The failing stage is not stable. The original red
  assertion remains, with public plan details on failure. A same seed does
  not fix how much of a timed comparison runs.
- #107: attained 15NT with C2 H10 H2 buried, Joker friend, S3 opening.
  Retained hand's no-trump assessment is noncompetitive, and the live explorer
  generates no diamond alternative. The diagnostic ran, but there is no pair
  to score: a satisfactory legal diamond operating plan must be tested before
  judging the retained 15NT or forcing an exact switch.

## Supplemental handoff: PREP-LONG-SPADE-NAMED-KING (#99 and #100)

Reproduce from engine, JDK 17:
- gradlew.bat testRegression --tests "*preservesTheBlockedLongSuitForItsCompletingFriend" --tests "*swappingTheUnrelatedSideSuitsKeepsTheSameDevelopmentPurpose" --offline
- gradlew.bat testExperimental --tests "*PendingPreparationComparisonTest.compareTheTwoArchivedLongSpadePlansWithMatchedSideSuitSwap" --offline

Both are one candidate-generation gap, not two independent engine root
causes. At 16NT, hold S4 S7 S9 SQ SA C2 C9 CJ CA JK and three idle low
cards: D2 H6 H8, or H2 D6 D8 in the mirror. Keep the five spades with
SK as named friend and hold the independent club control. Both returned
16NT SK candidates instead bury S4; in the finding from #99 their burials
are C2 CJ S4 and D2 H6 S4. The first confirmed omission is at the output
of DiscardPlanExplorer.explore, before paired plan ranking. Inspect the
discard-length pruning or per-purpose choice; the first internal operation
that discards this specific route is not proven. The regression guards
the candidate, not mandatory final selection. Keep different suit lengths,
a true alternative route, Joker-call pressure, and EV/risk of a live
investment as counterexamples to forcing the exact strategy everywhere.

## Verification

- Five of 47 pending rows resolved: three overly exact opening expectations
  rewritten, two execution rows for the same new confirmed candidate omission.
  There are 42 pending; two partially compared sides are not treated as two
  root causes. The original eleven handoff cases are unchanged.
- Targeted opening suite: 4/4 pass, including the unchanged control row.
  Targeted candidate-presence suite: both intended reds. Main Experimental
  comparison run: 4 diagnostics passed in 3m29s, plus the separate #107 probe.
  No Full run, engine edits, push or merge.