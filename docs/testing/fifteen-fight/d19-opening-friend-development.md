# D19 — low-side opening partnership comparison

Source baseline 4406489 (research-only commit; engine a659241). User approved
implementing the new friend-choice method after own-Mighty Kx study.

Strategy toggle `mighty.experimental.openingFriendDevelopment`, default ON.
Existing `mighty.ai.promotionFriend` remains enabled; D19 OFF preserves the
legacy comparison. No direct bidding threshold or time-limit changes.

## Implementation

Eligible suited preparations: no owned/buried Joker; own Mighty retained;
no independently cashable ordinary side top; one missing ordinary high
card above a developable retained side suit with legal low opener; own trump
resources. No changes to general no-trump or no-Mighty preparation.
The fixed preparation comparison generates exact FIRST, Joker, and ordinary
missing-high friend candidates with a common burial/lead. The earlier
structural evaluator's already selected valid FIRST/named plan is retained as
the baseline rather than unconditionally being reset to Joker. A planned
Mighty opener can be priced against the developing low-side entry.

Live final preparation screens all eligible low-opening groups with ten common
virtual draws, then confirms the selected opening's triple plus prior baseline
on 32 different common draws, within the existing promotion comparison budget.
Lightweight preparation compares the preferred development direction on three
common draws, bounded to 250 ms (check at each action, no partial pair accepted).
Completed light comparisons are cached by retained preparation, original seen
cards, public auction, ledger and strategy options. No actual opponent
allocation is used. Explicit friend and lead are retained through normal
RoundPreparation and bridge discard/friend/play; stateless friend calls reuse
a coherent exact plan while keeping their prior named friend on incomplete
comparisons. Cases involving a still-changing contract are not newly searched
in the fixed-contract final gate; this avoids unauthorized denomination
changes or assuming absent contract history.

The legacy route diagnostic required A removal, immediate trump return,
Mighty on the second trick and an eventual promoted-card cash following a
trump lead. D19 counts several alternate useful paths (including ally first
ruff followed by trump return and recovery), but does not force any one
specific route as a condition of adoption. A more significant bias was the
legacy rejection of any additional delayed recovery after an enemy Joker:
a named Joker friend has zero such enemy-Joker interruptions by definition.
D19 keeps this metric for diagnosis and tie-breaking; it is not an automatic
rejection. Compare actual chips, require improvement surviving removal of
the best single pair, and reject an increased number of severe failures/
backruns. Insufficient or timed-out evidence keeps the prior valid plan.
The existing 10-second study bidding budget and live configured limits
were not modified.

## Validation

Fixed Kx retained shapes from the independent 4406489 research: 32 hands x
2 contracts lightweight, 16 hands x 16-trump live preparation. These are
preparation decisions (not natural bidding qualification). Internal
comparison used separate virtual allocation seeds. Fixed old Joker opening
was the baseline for this controlled audit, not a claim about every legacy
autonomous preparation.

Initial implementation at 180 ms finished 32/64 light comparisons.
At 250 ms final implementation finished 46/64; 18 retained baseline because
the complete comparison could not finish. Light accepted FIRST twice and
a named ordinary A eight times, Joker remained in 54. Mean elapsed 178 ms
(max observed 323 ms due to an individual action crossing a clock check).
No new production time limit. Live 16/16 full comparisons completed, mean
1.83 s, max 3.61 s. Removing the route-specific enemy Joker rejection
changed FIRST adoption from 1/16 to 7/16, with 7 Joker and 2 A choices.
This is actual preparation choice, not a forced outcome.

Independent archive replay applied the chosen friend to identical initial
hands, burials, opening and allocations; no counterfactual after-the-fact
choice. No lead mismatches. Both comparison banks are separate from the
archive draws, and the live and quick archive sets overlap each other.

| Selection mode / test replay | Before fixed JK | D19 | delta (hand-cluster 95% CI) | Makes | Backruns |
|---|---:|---:|---:|---|---|
| quick 15 / quick 384 | +4.21 | +4.73 | +0.53 [+0.11,+1.07] | 219->229 | 3->3 |
| quick 16 / quick 384 | +2.71 | +3.28 | +0.57 [+0.06,+1.22] | 163->174 | 6->6 |
| live 16 / live 64 | +0.66 | +1.06 | +0.41 [-2.50,+3.41] | 22->23 | 3->1 |
| live 16 / quick 192 | +1.03 | +1.29 | +0.26 [-0.68,+1.19] | 68->72 | 5->2 |

Compare selection strategies, not merely forced-FIRST. Live independent
subsample remains uncertain, but the user-approved candidate is actually
available and can be selected, with no increased backrun in these cohorts.

## Regression

New D19 tests cover the exact three friend plans, preserving a previously
selected FIRST/A plan, no-Mighty/Joker/ordinary-opening exclusions, real
settlement over prescribed path, and real legal FIRST selection and H4
lead execution. Bridge parity includes stateless friend request -> same
cached exact low opener. Other selected D16/D18/F01/F08/defaults/legacy
promotion/timeout checks run.

Separate existing FirstFriendPromotionTest.actualPreparationUsesTheNamedKingToDevelopTheDiamondOpening
expects DK friend. Its unchanged own-Joker hand (outside D19 scope) returned
FIRST in three baseline a659241 runs and three D19 runs, same burial
C3 C4 CJ and D5 opening. Do not misclassify as a D19 regression or silently
rewrite the historical assertion.

No whole regression, engine launcher replacement or push. Research source
and data in d19-data. The prior executable remains unaffected until a new
build is requested.

Final selected tests 39/39 pass; bridge policy parity and decision-status
checks pass, including the new stateless suited friend -> H4 handoff. The
separate historical named-king baseline failure is left intact.
On three matched initial-hand bidding probes with the explicit 10-second
research limit, OFF -> ON timings were 6258->6262, 6033->6021, 6001->6002 ms,
and all three legal choices matched (15NT, pass, pass). This small sample
does not prove general bidding latency parity; D19 does not modify any time
limit. The final quick comparison's internal clock is checked between
actions; if incomplete, the current valid choice remains.

Reproduction: compile D19PolicyStudy.java with OpeningFriendRecheck.java
(in the earlier opening-friend-recheck research folder) against this engine.
Run D19PolicyStudy 32 quick 15,16 or 16 live 16. Use holdout.cjs with the
corresponding archived quick/live deal files; compare against fixed Joker
on the same retained cards and opening. OldNamedKingProbe.java reproduces
the preexisting failure in both jars. D19BiddingBudgetProbe.java true/false
uses the unchanged explicit 10-second research limit.