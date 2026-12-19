# Mighty milestone 09: credible rivals and bundled tumble preparation

Seven more archived executions finalized; 21 remain. Pairs preserve one deal
and compare the actual chip transfers with the public auction held fixed.
For standing bids above 13, this new sample required the rival's hand
assessment to support that strain at that height. It is a model-conditioned
sensitivity check, not proof that real opponents always bid accordingly.
The minimum first bid in row 9 is not restricted by that filter.

| ID | Left vs right | n | Better/tie/worse | Net chips, left minus right | Decision |
|---|---|---:|---:|---:|---|
| 4 | 16D / pass over 15D | 16 | 5/0/11 | −43 | Do not require the raise |
| 5 | 16D / pass over 15D | 16 | 6/1/9 | −53 | Still open: a new live run makes the third choice 15NT |
| 6 | 16D / pass over 15D | 16 | 5/1/10 | −97 | Conditional sample reverses the unconditioned +112; pass is viable |
| 7 | 16S / pass over 15S | 16 | 4/0/12 | −127 | Do not require the raise |
| 9 | 15C / pass over 13D | 16 | 5/1/10 | −40 | Accept pass in thin clubs; keep the competitive ceiling |
| 86 | 15NT exact DA tumble vs 15NT live CA | 20 | 16/2/2 | +408 | Confirmed bundled candidate omission |
| 103 | forced 17NT comparison vs live 16D | 20 | 5/0/15 | −600 | Keep primary diamonds/side control, not exact contract |
| 105 | forced 17NT comparison vs live 16D | 20 | 8/0/12 | −158 | Keep CA and diamonds; 16D is a legitimate choice |

### Supplemental handoff PREP-TUMBLE-CROSS-SUIT-CALL (#86)

Use gradlew.bat test --tests "*exampleConnectsBidDiscardFriendAndOpening" --offline
from engine. Original ten: S4 SA D6 DQ DK C6 CK H3 H7 JK; kitty SK D3 H2
after 15NT. Expected bundle: bury H2 H3 H7, call DA, lead C6 without taking CK out of the hand. More precisely, preserve CK and use
the low club C6 as the independent route. The standalone bidding, discarding,
friend choice and C6 play checks pass; live bundled preparation produced
CA friend with H2 H3 S4 discarded. DiscardPlanExplorer.explore offers some
DA plans, but sacrifices CK or selects the diamond lead/burial; the sampled
superior bundle never reaches the comparison. The regression checks
candidate presence, not final selection. On 20 control pairs the witness
succeeded 15 times versus 7 for live. Do not generalize to the wrong kitty
or a club ace already held by declarer.

Verification: after the second edit the grouped bid/preparation run was
11 pass / 1 red (#5 remains open). The separate #86 was the expected red
at the new candidate admission assertion after all component assertions
passed. The earlier #103 comparison saw 16D, and a direct run also reported
a legal 19NT whose resources meet the same guard. No claim that 19NT
outperforms 16D. No engine changes or Full.