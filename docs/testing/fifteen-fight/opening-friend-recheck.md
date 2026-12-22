# Opening-friend recheck — 2026-12-22 personal strategy

Baseline: personal/strategy 3445900, packaged engine a659241 (after F01, F02,
B09, D18, and void-friend point exposure fix). No strategy code or defaults
changed by this study.

## Scope and experimental design

The user asked whether, without an ordinary opening winner and with no
own Joker, it is better to call first-trick friend on a low card from Kx
(e.g. K4) or name Joker friend. User explicitly clarified that the intended
operation has the Mighty in the declarer's hand; no-Mighty boards were
excluded from the main results. The archived initial mixed study retains
those rows only as diagnostics. Do not treat them as admissible user bids.

Construct legal 13-card preparation shapes with own Mighty, no Joker, side
K and one low (two cards retained in that suit), its external ordinary A,
no naturally cashable ordinary side top, and 4/5/6/7 retained trumps equally
represented. Choose the common discarded three from the existing structural
ranking, first valid shape in the top 36 choices. No future hands used in
selecting discard. Initial 10 and kitty are a random split of the 13; the
study is conditioned on preparation, not naturally won auctions. Weak 4-trump
shapes are deliberately diagnostic and do not establish bid eligibility.
All boards start at 40 chips per player, zero pot. Freeze the legal final
contract at 15 or 16 trump (same denomination/shape/allocation), common
buried cards and the SAME low opening. Compare FIRST, named Joker, and
named ordinary side A. Only friend declaration differs. Every subsequent
card is selected by the actual corresponding engine policy; no forced
return or future cards. Use actual declarer chip movement. The FIRST
winner is identified by rule. All opponent information in replay belongs
only to that player; public options do not see future actual cards.

Initial mixed batch 32 shapes (16 own Mighty), 12 residual allocations each.
Fresh own-Mighty-only batch 32 shapes x12. Main sample 48 distinct prepared
hands, 576 paired residual allocations per contract; 15 and 16 share these
same deals and are not independent of each other. Exact K4 subgroup 312.
Hand-cluster 95% bootstrap intervals, 10,000 resamples; do not count 12
allocations of the same hand as independent initial hands. Live subset
16 fresh hands x4 of the same allocations per contract, not independent
holdout relative to quick.

## Quick policy: main results (each row 576 boards)

| Contract | Friend | Actual chip mean | Team pt mean | Make % | Backruns |
|---|---|---:|---:|---:|---:|
| 15 | FIRST | +4.31 | 14.91 | 56.6 | 2 |
| 15 | JOKER | +3.52 | 14.61 | 54.7 | 5 |
| 15 | A | +3.38 | 14.61 | 52.8 | 3 |
| 16 | FIRST | +3.19 | 14.93 | 44.8 | 3 |
| 16 | JOKER | +1.77 | 14.59 | 39.2 | 9 |
| 16 | A | +2.13 | 14.61 | 41.5 | 5 |

FIRST minus JOKER: 15 +0.79 CI [-0.08,+1.65], W/T/L 243/157/176
(27/5/16 hand means); 16 +1.43 CI [+0.47,+2.40], W/T/L 247/156/173
(30/0/18 hand means). FIRST minus A: +0.93 [+0.45,+1.45] at 15;
+1.06 [+0.52,+1.66] at 16. Fresh batch separately FIRST-JOKER +0.77
[-0.32,+1.88] and +1.29 [+0.05,+2.55]. Neither hand count nor interval
justifies forcing FIRST in all hands.

| Trump length | 15 FIRST / JK / A | 16 FIRST / JK / A |
|---|---|---|
| 4 | -3.31 / -4.29 / -5.14 | -5.49 / -6.11 / -7.33 |
| 5 | +2.76 / +2.17 / +1.47 | +1.40 / +0.10 / -0.18 |
| 6 | +6.43 / +6.68 / +6.74 | +5.13 / +4.65 / +5.53 |
| 7 | +11.36 / +9.53 / +10.46 | +11.74 / +8.43 / +10.51 |

7 trump FIRST-JOKER: +1.83 [+0.64,+3.06], +3.31 [+1.26,+5.24].
5+ trumps only: 15 +6.85/+6.13/+6.22; 16 +6.09/+4.39/+5.29.
Exact K4: 15 +4.03/+3.21/+2.87; 16 +2.65/+1.21/+1.25.

## Why

In 15: ordinary A consumed at first trick 83.0% FIRST vs 46.2% JK
vs 87.0% A; declarer actually wins with K later 63.9% vs 44.3% vs
64.2%. 2nd trick trump return by the eventual friend 86.6% vs 27.6% vs
66.1%. The FIRST winner holds Joker 24.3% of the time. A first-trick
ruff happens 14.9% (86/576) in FIRST; on these paired deals, FIRST/JOKER/A
chip means +4.28/+2.53/-2.40 at 15 and +2.74/+0.12/-4.33 at 16.
When the FIRST first trick removes A (478), FIRST-JOKER +1.03/+1.95.
Where it does not (98), FIRST-JOKER -0.35/-1.12. These are descriptive
post-action subgroups, not input features or independent causal effects.
The friend may ruff usefully without removing A; do not use A consumption
as a hard gate. Early hand recovery by trick 3 is actually slightly greater
with named Joker (87.2% vs 85.4%), unlike the immediate trump return rate.
This is the contrast between immediate entry/development and retaining the
Joker's second control.

Adverse hand fresh #21 (15: FIRST -0.50 vs JK +7.83; 16: +0.17 vs +6.50):
SPADE; post-discard S A Q T 4 2 / D A(Mighty) 5 3 / H K5 / C void.
Same seed 410301000 at 16, FIRST -4, JK +16. H5 led, HJ captures first
without removing HA. Under FIRST that newly recruited friend returns SK
and an opponent's Joker intercepts. Mighty recovery and S A Q T follow,
but D3 and D5 remain exposed. Under Joker friend, the actual Joker wins
the trump request on trick 3, cashes club A while the declarer sheds HK,
and returns S7 for SA; S4 remains as a later recovery. This is not a rule
against first-trick friend; it is a real alternative path with two distinct
special resources and side disposal. Conversely, fresh #24 (weak 4-trump
diagnostic) favors FIRST strongly (+9.17 in both contracts).

## Current implementation

Candidate audit: all 48 own-Mighty shapes contain an exact Kx low-opening
FIRST alternative in PromotionFriendComparison.alternatives; no remap for
the tested Joker baseline. The fast preparation path calls
preferLowOpening and does not run the optional paired comparison at every
inner deal. Live preparation can refine on the 10-pair screen, 32-pair
confirmation. Its routeCompleted criterion explicitly requires first-trick
blocker removal, immediate allied trump return, Mighty recovery on trick 2,
later trump draw and promoted-card cash. qualifies additionally requires
positive route gain, clear paired settlement gain and no added severe
failures or stalled Joker recoveries. This is narrower than the user’s
actual strategic premise: a useful first-trick ruff or subsequent
different lead recovery may be valuable even without exact sequence.
This study does NOT change that gate or bidding/preparation policy.

## Live-policy replay (same 16 hands x4 matched allocations)

| Contract | FIRST | JOKER | A friend | FIRST-JOKER hand-cluster 95% CI |
|---|---:|---:|---:|---|
| 15 | +4.19 | +3.50 | +2.66 | +0.69 [-2.19,+3.59] |
| 16 | +3.53 | +0.66 | +0.88 | +2.88 [-0.69,+6.28] |

Make 15: 36/64 FIRST, 38/64 JK, 32/64 A.
Make 16: 30/64 FIRST, 22/64 JK, 23/64 A.
Backruns 15: 0/2/0; 16: 0/3/1.
Actual K cash 15 65.6/35.9/67.2%; 16 64.1/35.9/65.6%.
A consumed first 87.5/40.6/89.1%; friend trump return on trick two
85.9/25.0/62.5%. Live 7-trump subgroups of 16 deals:
15 +10.00/+5.50/+8.50; 16 +9.75/+3.38/+7.38.
15 6-trump: +7.63/+9.38/+7.75, a real counterexample to a length-only
FIRST rule. Live mean first-friend advantage is directionally consistent
with the large quick comparison, with broad confidence intervals.

On exactly these 64 live layouts, quick means 15 FIRST/JK/A =
+4.13/+2.91/+2.66; 16 +3.28/-0.06/+0.91. Matching individual actual
chip settlements 56/57/59 of 64 at 15 and 56/57/56 at 16 respectively.
Do not treat live and quick as separate independent datasets.

Recommendation: FIRST is the stronger initial candidate for this Kx
development family, notably 7 trump and 16, but Joker remains valuable
where development is unlikely or a second special reclaim and side cash
are needed. Retain comparison rather than a fixed declaration. A named
ordinary A remains possible, especially where an early ruff is unlikely.
No bidding thresholds or engine changes; this experiment compares operations
conditional on the contract being awarded. No execution rebuild.

## Reproduction

Compile OpeningFriendRecheck.java and OpeningFriendCandidateAudit.java
against the archived engine jar (build a659241). Run:
```
mighty.ai.preparation.OpeningFriendRecheck 32 12 light 78261222 410180000 15,16
mighty.ai.preparation.OpeningFriendRecheck 32 12 light 98261222 410280000 15,16 mighty
mighty.ai.preparation.OpeningFriendRecheck 16 4 live 98261222 410280000 15,16 mighty
mighty.ai.preparation.OpeningFriendCandidateAudit
```
Raw gzipped TSVs and JS analysis in opening-friend-recheck/. Original
quick file lacks the final two diagnostic columns added before fresh
runs; analysis accepts both. Data has completed 2304/2304/384 arms
respectively, no errors. Primary own-Mighty totals: 3456 quick arm-games
(576 deals x 2 contracts x 3 strategies), 384 live (64 x 2 x 3).
