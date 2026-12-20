# Queen-high seven-card clubs: open 15NT, yield or switch

A separate claim from responding to an opponent's standing 15H. The actor
opens the auction, holding CQ CJ C10 C9 C8 C6 C4 S7 D5 H3. This is a
synthetic representative, not the reconstructed historical hand.
Opening-seat pass is illegal under the current game rules.

## Matched paths

- Direct: open 16C; concede any overcall; if still declarer, play 16C.
- Conditional: open 15NT; pass on any overcall (a legal overcall after 15NT
  is at least 16); if the bid holds, change to 16C BEFORE_KITTY and play 16C.
  Exact 15NT -> 16C is illegal after the kitty, as checked by the rule API.
- Pressure sensitivity: the same conditional path, against the existing
  extra pressure response around our 15NT, on the same 64 boards. Direct
  16C never triggers that augmentation. This is not an independent sample.

Do not test deliberately playing this hand at 15NT. All strategy paths use
the existing quick auction response, sampled preparation and strategic play,
then collect actual net chips (40 each, zero pot). Rival preparation is not
forced. Natural boards are unconditioned except for the fixed ten cards;
the replay allows at most the first rival overcall as in the existing light
model. The fast opponent action is not a measured human overcall rate.

| Path | Boards | Mean chips | Own award | Made as own | Backruns as own |
|---|---:|---:|---:|---:|---:|
| Open 16C | 64 | +2.781 | 49 | 23 | 0 |
| 15NT, yield or switch | 64 | -1.391 | 4 | 2 | 0 |
| 15NT, added pressure | 64 | -1.016 | 4 | 2 | 0 |

Conditional minus direct: -4.172 chips/board, approximate paired 95% CI
[-7.324,-1.020], 23 wins / 6 ties / 35 losses. On the four boards both won
the auction, the net result was identical. On 45 boards the conditional
opening conceded when the direct opening retained the bid, for a total
difference of -293 chips. Pressure sensitivity: -3.797 chips/board
[-6.971,-0.623] on those same boards under altered responses. The actor was not selected as
friend after yielding in these measured branches.

This supports direct 16C only for the modeled rivals and representative
hand. The mechanism is frequency and cost of relinquishing declarership,
not a difference in playing 16C once awarded. It does not invalidate the
conditional route against tables that challenge 15NT less often.

## Actual engine preparation after holding 15NT

On eight sampled auctions where 15NT held, run live RoundService preparation
at real starting balances with no draw/hidden numbering supplied to the
decision. It switched before exposure of the kitty to 16C on all eight.
Final contracts were 16C (seven) and 18C (one), never 15NT. The post-kitty
18C is observed, not an adjudication of that raise's merit. The experiment
now checks the before-kitty switch and prohibits finishing preparation at
15NT on these representative boards. This is conditional on having been
awarded 15NT; it does not say the live bidding engine would open 15NT.

Engine baseline e1d006d; no changes to production policy or launcher.
Reproduce from engine:

gradlew.bat testExperimental --offline --tests "*PendingAuctionComparisonTest.comparesFifteenNoTrumpStealAndConditionalClubSwitchFromOpening" --tests "*PendingAuctionComparisonTest.auditsLivePreparationWhenTheQueenSevenActuallyWinsFifteenNoTrump"
