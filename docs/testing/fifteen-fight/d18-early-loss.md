# D18 — 먼저 맞기 / early unavoidable loss

Status: personal/strategy default ON (`mighty.experimental.declarerEarlyLossTiming`).
User-approved principle, distinct from D16. Baseline source 4a4b13f (B09-01/02).
No bidding threshold, preparation budget, or existing strategy default changed.

## Policy

When on lead with one singleton non-top side card and otherwise controlled
cards, evaluate taking the possible loss now rather than after cashing winners.
For a suited contract the remainder must be controlling trumps/specials;
for no trump an own Mighty or playable Joker must allow recovery. No outside
live specials, no Joker recovery with the gun still outside, no full contract,
no extra unresolved ordinary promotion, no unidentified team, no speculative
first lead, and no more than five cards initially. Current legal point ceiling
uses a seat/card matching bound and must fit remaining opposition point budget.
This bound is conservative; it is not a claim that the opponent will score it.

D18 compares a bounded public-compatible distribution bank (up to 16 unique
assignments, 32 attempts, bounded search). Each seat's mandatory response
constrains the immediate point exposure; a delayed cash sequence constrains
which single card that seat could retain. This is a pressure estimate, not
expected actual chips and not a promise that the final loser must lose.
A pressure-positive arm is confirmed with at most six matched lightweight
continuations. Require positive chip gain, not a single best pair alone, and
no additional contract failure. Friends' actual choices and alternate returns
are part of the continuation, not a hard veto based on their potential to win.
The reconstructed decks depend exclusively on the declarer's own cards,
burial, public plays, team evidence and possible card holders; the actual draw
is never queried. Hypothetical chip draws are scoped and restored. Inner
continuations bypass D18 to prevent recursion. Both normal and lightweight
paths share the same decision gate after D16/D08-R2. No new fixed card rules.

## Verification

`D18EarlyLossTimingTest`: two fully replayed legal positive cases (15C with
C10/C9/D2; 16NT with SA/JK/CJ/D2), both actual and lightweight entry points;
full contract, NT no own recovery, and hidden swap preserving observed data.
Existing relevant D16, B09 and defaults checks also run. This is a narrow
starter implementation; more than one water card, earlier lead, conditional
promotion, uncertain trump control and incomplete role information are out
of scope, not rejected as strategic concepts.

## Matched results

The hands/contract/burial are fixed legal constructed cases, not natural
auctions. Independent shuffled opponent allocations within each cohort; the
same seed/layout can be reused across friend tests, so do not pool cohorts
as independent. Scripted rows force only a common legal opening cash prefix,
skips are prefix-ineligible (not scoring failures). Autonomous rows use normal
card play from trick one with the fixed contract/preparation. Other seats use
the same unchanged policy. 40 chips per seat. All successful in both arms.

| Friend / mode / play | Contract | Valid | Changed | Actual chips OFF / ON | Delta |
|---|---|---:|---:|---:|---:|
| DA / quick / prefix | 15C | 119 | 56 | 1718 / 1662 | -56 |
| DA / quick / prefix | 16NT | 128 | 0 | 4920 / 4920 | 0 |
| DA / quick / autonomous | 15C | 128 | 51 | 1838 / 1836 | -2 |
| DA / quick / autonomous | 16NT | 128 | 0 | 5120 / 5120 | 0 |
| HJ / quick / prefix | 15C | 55 | 29 | 728 / 746 | +18 |
| HJ / quick / prefix | 16NT | 64 | 10 | 2076 / 2116 | +40 |
| HJ / quick / autonomous | 15C | 64 | 33 | 862 / 868 | +6 |
| HJ / quick / autonomous | 16NT | 64 | 48 | 1920 / 2140 | +220 |
| HJ / live / prefix | 15C | 14 | 9 | 178 / 190 | +12 |
| HJ / live / prefix | 16NT | 16 | 4 | 536 / 548 | +12 |
| HJ / live / autonomous | 15C | 16 | 7 | 210 / 204 | -6 |
| HJ / live / autonomous | 16NT | 16 | 14 | 504 / 536 | +32 |

Live 16-seed subsets overlap quick HJ. All 750 quick and 62 live pair
executions are counted separately, no increase in failures or backruns in
these deliberately strong hands. No claim of all-hand or all-auction
profitability. In particular DA can take the final water card or an opponent
may discard its side stopper when expecting a sweep: premature loss has
real disadvantages (e.g. 30180002, 18 -> 12). With HJ, seed 30280009
16NT gains 32 -> 40, while 30180000 15C gains 12 -> 14. D18's purpose
is the user's principle even against defenders who retain scoring cards;
do not overfit to a defender who prematurely discards the winning card.
User explicitly says waiting for friend can work, but early loss is often
better; preserve both paths.

Warm observed mean per compared action, microseconds OFF/ON, quick HJ:
383/8385 scripted C, 408/1451 scripted NT, 284/1370 autonomous C,
244/1926 autonomous NT. Live HJ averages are 878/18885, 11649/10924,
354/1444, 338/2494 respectively; sequential timing and JIT effects are not
a guarantee of production latency. Exact bounded additional work only
after a narrow structural gate. Existing deadlines unchanged. Broader
preparation and natural auction time impact remains future validation.

Raw final data: `d18-data/{da-quick,hj-quick,hj-live}.tsv.gz`.
Replay: compile `D18EarlyLossReplay.java` against the engine jar and run
`mighty.ai.play.D18EarlyLossReplay 128 light DA`,
`64 light HJ`, or `16 live HJ`. The fixed seeds are research only.

## Personal Windows release

Source commit: bae0e38e6754f9ee2db6d2887615d1b78de77300.
Selected 17/17 tests, bridge policy parity and decision status passed.
Packaged x64 launcher booted with no JVM overrides at the default port.
The running bridge hash matched the packaged and ZIP jar, D18 default ON,
all preceding adopted options unchanged; actual HTTP D18 returned D2
(16 compatible distributions, ceiling/budget 4/4, paired gain +20/6);
B09-02 returned DK; F01 wait H2/call JK, F02 SA friend, B08-R2 16NT.
The previous package was not overwritten. No push/full regression.
ZIP SHA-256 043b99c8614b8311b116d8e529adc41bc14f39d9359f0cdaa364a9e0316eb687,
16,290,408 bytes. See d18-data/package-smoke.json.