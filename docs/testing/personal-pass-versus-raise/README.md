# Personal strategy: pass versus competing at 16

Engine snapshot: 33aa5fe; no production changes. The old conversation provides
a Q-high seven-card trump structure with three side losers, not a full tape.
The boundary stimulus models that structure; it is not a recovered historical
hand. Controls are from prior audit fixtures, not picked using these samples.

Each pair uses the same five hands, three kitty cards, and starting ledger
(40 each, zero pot). The next seat to act faces a standing 15. We force only
pass or the lowest legal 16 in the tested denomination, then use the existing
light auction continuation, before-kitty contract change, sampled preparation,
strategic card play, and collected RoundSettlement. Hidden hands are only
used by the offline fixture and each simulated actor sees its own hand.
The standing bidder's hand must qualify for 15 in that suit under the hand
assessment, not necessarily emit the exact bid under full or human policy.
These are conditional estimates for the fixed seat and opponent model.

| Case | Our ten | Standing | Raise | Pairs | Pass chips/board | Raise chips/board | Raise - pass (paired 95% CI) |
|---|---|---|---|---:|---:|---:|---|
| Boundary pilot | CQ CJ C10 C9 C8 C6 C4 S7 D5 H3 | 15H | 16C | 32 | +0.188 | +2.875 | +2.688 [-2.621, +7.996] |
| Pass control | SA SJ S8 S3 DJ D5 D4 D2 H10 C4 | 15D | 16D | 32 | +0.063 | -5.438 | -5.500 [-9.291, -1.709] |
| Raise control | SA SK S5 S3 D10 HA HK HQ H2 JK | 15C | 16H | 32 | +3.281 | +21.063 | +17.781 [+1.620, +33.942] |
| Boundary independent holdout | same boundary hand, new seed range | 15H | 16C | 64 | -2.344 | +2.031 | +4.375 [+0.529, +8.221] |

In the holdout the forced raise produced 36 better and 28 worse net outcomes
against pass. The actor became declarer in 64/64, made the final contract
23/64, and had no backruns. Drop the best paired result and the mean
advantage is still +3.619. Pass never made the actor a friend in this
particular boundary fixture. The two control pass arms did make that actor
the friend on 25/32 and 30/32 boards, so the comparison includes friend
settlement. The live raise control selected 15NT, which is not the forced
16H tested here; this experiment does not rank the two bids.

The default bid on the boundary was pass in both measured invocations.
It reached EXTRA_LIMIT with zero complete paired comparisons. In the second
trace the initial screen started three candidate actions, found an accepted
deal on the fourth draw, and finished two rounds before time ran out.
That is an incomplete decision, not a measured live preference for pass.
The holdout favors 16C in this modeled spot, not in all queen-seven shapes
or against human opposition. Do not change the fallback or hard-code a bid
from this single synthetic hand. Next compare the first-pair cost and test
other rank/seat/rival-policy combinations.

Reproduce the two opt-in runs from engine (not part of normal quick tests):
gradlew.bat testExperimental --offline --tests "*PendingAuctionComparisonTest.comparesPersonalPassVersusRaiseAtTheQueenSevenBoundary"
gradlew.bat testExperimental --offline --tests "*PendingAuctionComparisonTest.independentlyConfirmsTheQueenSevenBoundary"

Pilot: 2m 06s Gradle wall. Holdout: 2m 25s Gradle wall. These include compilation
and the live-decision probes. The two XML runs each passed their experiment
checks; no full regression was run. Per-board records are retained alongside.
