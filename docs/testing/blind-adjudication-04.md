# Mighty blind review 04: implementation and triage

Scope: ten adjudicated cases from the 108 archived failures. Original row numbers
refer to physical lines in [restructure-full-failures.csv](restructure-full-failures.csv).
See [final-failure-disposition.csv](final-failure-disposition.csv) for the current
per-execution status and [final-engine-handoff.md](final-engine-handoff.md) for the
original eleven unrelated engine handoff cases. This supplement records the
user-confirmed operating principle for an exact public state, not a proof of a
universal play rule or a new unconditional expected-chip estimate.

| Q / row | User ruling and policy result | Disposition |
|---|---|---|
| 1 / #19 | Offer 16NT against 16C; use the kitty to decide whether to lean into hearts. Old test forced 17NT; actual response is still pass. | Updated protection, confirmed red. |
| 2 / #21 | Offer 16NT against 16C with own Mighty and playable hearts. Old pass expectation was wrong; actual 16NT passes. This only refers to the replacement question; no ruling on #22 with 17C. | Updated test, passes. |
| 3 / #26 | Pass over 17D. The five-heart hand can put 18H into legal comparison without having to offer it. Actual pass; candidate-generation assertions still pass. | Updated test, passes. |
| 4 / #31 | Bury all three low diamonds, call HK; cash CA CK then HA, use H3 to meet the friend. Actual 18NT buries D2 D4 H3, chooses FIRST_TRICK and opens S3. | Updated protection of burial and friend, confirmed red. Later tricks are the proposed plan, not verified results. |
| 5 / #97 | Keep 17NT. Bury D6 D9 C9 and call CA, start with DA, then the low-club call to get a heart return for Mighty and HA. Live runs chose 20H once and 17NT another time. At 17NT the returned plan buried C3 D6 D9, chose Joker friend, and planned DA then H4. | Confirmed missing candidate, before comparison. All 10 generated 17NT candidates lack the approved burial, and none designate CA. Ranking 17NT versus 20H after admitting the route is a separate question. |
| 6 / #35 | On the scoreless H3 opening use HA, keeping Mighty even with three seats behind. HA is not secured against a ruff; this deliberately accepts that risk, not a general rule against early Mighty. Actual HA. | Updated test, passes. |
| 7 / #64 | Opposition with an established long heart run and public declarer void should collect a point now with H10. Actual H5. | Updated protection, confirmed red. |
| 8 / #67 | The assumed 15NT is itself the issue: the card set lacks a strong main suit. That does not settle whether H2 or Joker is better at trick five after accepting that premise. | Removed only this obsolete policy assertion parameter. The valid-plays replay in BlindPlayTapeVerificationTest still documents the tape; adjacent 16NT #68 remains (display index now 3 instead of 4). |
| 9 / #76 | Preserve the last trump for the diamond pressure; user chooses D3. Test permits D3/D9 for this snapshot because either preserves trump without giving up the DQ point. Actual DQ. | Updated protection, confirmed red. |
| 10 / #82 | Bank SJ with the trick now instead of having it caught by the external SQ. Actual SJ. Distinct ranks in #83–85 were unchanged in this blind batch; later paired evidence is recorded in [paired-audit-05.md](paired-audit-05.md). | Updated test, passes. |

## Supplemental engine handoff: five confirmed differences

Run from the engine directory with JDK 17. Commands run by method, so neighboring
parameter rows may also run; their outcomes do not change the adjudicated row.

- **BID-SPREAD-16NT (#19):** RuleBiddingPolicyTest.java,
  gradlew.bat testSlow --tests "*scatteredTopRunsAndJokerContestSixteenClubsWithSixteenNoTrump" --offline.
  Seat 0 opens 16C; seat 1 holds S5 DK DA H2 H8 HA C4 CK CA JK, 40 chips.
  Preserve the 16NT decision rather than forcing 17NT or passing. First confirmed
  mismatch is the final RuleBiddingPolicy.choose decision; 16NT legality does
  not prove it survived the shortlist or value comparison. Check both. It does
  not require bidding over an opponent's 16NT or a weaker scattered hand.
- **PREP-NAMED-HEART-ENTRY (#31):** RuleBiddingPolicyTest.java,
  gradlew.bat testSlow --tests "*comparesTheBiddersHonorWithTheUsualFriendAfterKitty" --offline.
  Seat 0 holds SA SK SJ S3 HA H3 CA CK C7 JK plus D2 D4 D6. Seats 0/1
  exchange 15NT/16H/16NT/17H/17NT/18H/18NT; seats 2–4 pass in cycle one
  and seat 1 then passes. Exact conflicting plan is from PreparationPlanner.choose;
  inspect DiscardPlanExplorer candidate inclusion versus ranking. Keep the low
  entry H3 and alternate control before the HK friend call. The prior public
  heart bids do not determine the holder of HK. Do not transfer this result to
  a kitty with diamond honors or HK itself.
- **OPP-NT-VOID-CASH (#64):** PlayFeedbackRegressionTest.java,
  gradlew.bat testRegression --tests "*leadsPointsWhenFourPointsRemainEvenWithoutKnownWinningAlly" --offline.
  Seat 0 declares 17NT, Joker friend not revealed. T1 seats 0–4 C2 CA C3 C4 C5;
  T2 seats 1–4,0 H9 H2 H3 H4 D2. Seat 1 holds H5 H6 H7 H8 H10 HJ HQ HK,
  owns the lead and has one point. Both ranks legal, H10 expected vs H5 actual.
  TurnTrace identifies OppositionLeadStrategy.attackNoTrumpVoid (line 211);
  no later revision. Keep low pressure when the award is a suit, leader could
  ruff, or the public distribution does not establish the same heart run.
- **DECLARER-LAST-TRUMP-HOLD (#76):** SideHonorSweepTest.java,
  gradlew.bat testRegression --tests "*holdsLastTrumpAndDiscardsWithoutFeedingPoints" --offline.
  Rules replay verifies all cards and the public tape. Seat 0, 16H no friend,
  specials spent, has DQ D9 D3 H2 on trick seven after C8/S10/C5;
  seat 1 is still to play. Hold H2 and discard a zero-point diamond; actual DQ.
  TurnTrace identifies DeclarerShedding.choose (line 167), no later revision.
  Do not change a necessary immediate winning ruff or cases where the point honor
  cannot be retained safely. This is an exception to point-card shedding when
  saving a trump is useful but the extra point given now is avoidable.

- **PREP-NAMED-ACE-SIDE-CALL (#97):** NoTrumpClubKingDiscardTest.java,
  gradlew.bat testRegression --tests "*keepsClubKingAndCallsClubAceOnTheSameCandidate" --offline.
  Seat 4 opens 15S, 0/1 pass, seat 2 offers 16H, 3/4 pass, then 17NT.
  Post-kitty cards SA DA D6 D9 HA HQ HJ H8 H7 H4 CK C9 C3.
  Desired D6 D9 C9 buried, CA friend, DA then a low club call and heart
  return. The failure diagnostic rebuilds the live explorer outside its
  decision-time budget: 10 17NT candidates, no CA friend and no matching
  burial even with a different friend. The earliest proven omission is
  DiscardPlanExplorer.explore before PreparedScores.chooseDiscard. Inspect
  Hand.generate, particularly the no-Joker CALL_JOKER path restricted to
  a main-suit outside honor and early returns when there is no useful lead
  or call card. This is not a reason to force every missing side ace as
  friend: the low club, reachable return and the declarer's recovery must
  all be viable. Compare against the live 20H/Joker-friend alternatives only
  after the candidate is admitted; no paired EV claim yet.

Verification: initial selective run included 25 invocations across the relevant
methods (not counting the two stable preflight bidding controls). Exactly 9
adjudicated row variants remained runnable: four pass and five verified red.
Narrow follow-ups captured traces and isolated #97 before scoring. Other red rows in those same parameterized methods
remain independent. No Full, engine changes, push, or merge.