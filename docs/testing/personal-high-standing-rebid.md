# High standing rebid: keep the comparison anchored

Reproduced the club-side audit case on 68a7a99 through RuleBiddingPolicy:
own 15NT, rival 16H, other seats pass, own 16NT, rival 17H.
Live candidates included pass, 17NT, 18S and 18C. There was no timeout
and no missing 17NT candidate.

The initial all-pass comparison selected 17NT. The continuation comparison
temporarily selected 18C at 3 completed paired deals (164 vs 66 chips).
At 8 deals 17NT led 206 to 160, and at 12 it led 304 to 184.
The previous code asked 17NT to establish a new clear gain over the
interim winner rather than asking whether that winner still justified
replacing the original baseline. That made the result depend on a prefix.

For the ordinary additional comparison against a standing 17+ bid, keep
the original baseline unless the current best challenger still shows
a clear paired gain against it. Do not wait for a reverse confirmation
to restore the baseline. Other auction paths and candidate generation
are unchanged. No hands, ranks, suits, or sample outcomes are hardcoded.
This corrects selection under the engine's own samples, not the strategic
representativeness of those samples or the previous independent six deals.

Reproduce in engine with:
gradlew.bat testQuick --offline --tests "*EstablishedNoTrumpRebidTest"

Related run: four of five passed. The archived case 7's earlier response
to 16H still selects 17S rather than 16NT on the current branch; that
independent earlier step is unchanged. The direct second-rebid test
supplies the public 16NT and verifies the newly repaired 17H response.

## Earlier response: 15NT / rival 16H

This first rebid had a different cause. The live defense evaluator finished
all six matched boards with no timeout. Pass totalled +50, 16NT +344 and
17S +140. 16NT was in the candidate list. It had one main-suit collapse
but no collapsed backrun. Because any collapse triggered the stricter
paired comparison to pass, the dispersed 16NT payouts failed the gate;
17S passed it with more uniform positive deltas.

The best single 16NT-over-17S delta was +138; removing it leaves +66.
Against pass, removing the best +152 still leaves +142. For the existing
structurally supported spread-NT shape, a complete matched screen now
allows the 16NT defense to win when its chip gain over both pass and the
ordinary winner survives removing the largest favorable paired result.
A collapsed backrun still disqualifies it. Partial screens, other hand
structures, named-king counters and candidate generation are unchanged.
This check is robustness to one payout, not a claim of statistical
certainty from six boards.
