# Fourth strategy-audit batch

- User-facing packet: [blind-review-04.md](blind-review-04.md), ten decision questions. Question 2 is archived row #21, not the prior B03/#22. The first copy used row #22. Its hand matches earlier B03, but that earlier opponent was 17 hearts rather than 17 clubs, so neither the fixture nor the answer is equivalent. Row #22 remains unchanged; the replacement #21 is in the packet and worklist.
- Every original one of the 66 unresolved executions is indexed once in [remaining-strategy-worklist.csv](remaining-strategy-worklist.csv). Grouping sets the next verification step, not a universal decision on all members of a group.
- Two plausible play tapes without an existing full validation (#64 and #67) were replayed through RoundState with all 53 cards. Both passed; this proves admissible public prefixes, not the best next action.

## Independent paired results

Targeted `PendingStrategyCounterfactualTest` fixes the acting observation, auction, buried cards and public transcript. It compares two or three legal moves on the original complete deal plus 15 seeded, one-card-exchange neighbors that can legally replay the same transcript. Play concludes under the normal rule policy; actual settlement uses 40 chips per player and no pot. This is local sensitivity evidence, not an unconditional EV estimate or an independent random-deal confidence interval.

- #50: ♣2 (friend keeps lead), ♣Q and ♣K (declarer takes lead) tied on actual acting-player chips in all 16 comparisons apiece. Replace the exact ♣2 oracle in that fixture with a legal action that retains the declaring side's trick; don't export any high-cover/low-cover rule to other hands. The rewritten test passes its targeted run.
- #71: ♥A preserved the club cover and returned +1 acting-player chip over ♣J in 11 of 16 nearby pairs, with five ties. Evidence favors ♥A in this local family, but does not yet establish a universal operating-suit defense or justify an engine handoff from these correlated deals alone. Retain the earlier test discrepancy and widen the independent distribution/decision comparison.
- #37 and #49 should not be presented as natural blind examples: #37 forces NoFriend while ♦A is buried in a spade contract and declarer shows no Joker; #49's declarer already proves only one retained trump was available after burying. These do not prove the engine's policy is wrong. Their potentially useful weakened-trump/side-defense themes require a better setup, not extrapolation from the suspect tape.

- #55: testing the inferred-friend 16-heart tape with legal allocations, the explicit H9 lead lost to D2 in all 16 nearby pairs (total H9 minus D2: -162 actual chips). This supports the local risk hypothesis. A fixed one-swap neighborhood does not justify a universal no-trump-exchange rule when ally ownership is not public.
- #25 is exact old B02: 16 clubs from seat 0; seat 1 has SA SK CK CQ CJ C7 C2 D5 H4 H2. Expected PASS as already decided. Current policy offers 16NT in the targeted test. The independent fixed 32-deal comparison of team exposure and evaluated options still passes; it does not override the direct policy verdict. Reproduce from engine with gradlew.bat testSlow --tests "*RuleBiddingPolicyTest.passesRatherThanContestingSixteenClubsWithMightyAndFiveClubs". This is a separate new confirmed case in addition to the preserved original 11, not an extrapolation from the blind 04 questions.

The other failing tests remain visible; the original 11 confirmed engine reproductions are unchanged. Scenarios with differences are not automatically deleted. No Full run, production change or changes to the other agent's previously passing test set.

## User answers and selective results

[Blind adjudication 04](blind-adjudication-04.md) links the original physical rows to
the updated checks and observed choices. Of the ten exact cases, four are
confirmed policy discrepancies, four corrected expectations pass, one rejected
synthetic parameter was removed, and one live preparation comparison remains
open. The original eleven handoff cases are unchanged. #22 remains independent.
