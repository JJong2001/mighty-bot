# Final independent no-trump validation

This panel is disjoint from the prior 24 original hands. Starting shuffle seed is 2091040380, scanned sequentially. Selection is based only on the declarer's 13 cards: own Mighty and Joker and longest ordinary suit of at least four; no result, unseen allocation, or later action determined inclusion. The 32 accepted hands alternate fixed 16NT and 17NT awards. This is a conditional preparation/play assay, not natural auction frequencies, not a population estimate, and not additional samples for the original 24.

Cumulative arms: A current; B A+D15-R (refined); C B+D08-R2; D C+D16 including N5; E D+D17. All other switches are read from declarer-final-current.jvmargs; B08-R, D14 send/receive and other existing exploratory switches remain OFF. A live PreparationPlanner.choose call resolves contract/burial/friend/lead for each arm; the exact same preparation and complete allocation are played in live and contract-trial modes. Play run is independent by arm; play switches do not alter other seats. The actual balance schedule is fixed at 40 for each seat. Seed-dependent rotation balances preparation call order but does not eliminate deadline/JIT variance.

The outcome is immediate actual ledger chips, not nominal points; intervals are paired t intervals by original hand. Same-frame interventions compare the active arm with its immediate predecessor at the same player's decision on the active arm trajectory; this is distinct from comparisons at the first end-to-end divergence (which can originate in preparation). Live/trial pairs reuse the exact same preparation; first trace mismatch and all three most adverse live E-vs-A replays are in the summary JSON. If scores tie, extreme comparisons are listed in seed/order order. Raw paths record every commitment, including live-only SETTING where applicable. Diagnostic FINE logging explicitly reports known timeouts or fallbacks where the current code exposes them; non-emitted status is recorded as unknown, never inferred as a completed conclusive comparison. Timing is local wall-clock with diagnostic logging and concurrent machine load, not an isolated latency SLA.

Reproduction: compile engine/src with local Lombok and compile D15IndependentReplay.java and FinalNoTrumpIndependent.java into the same isolated output directory. Run Java with @docs/testing/fifteen-fight/declarer-final-current.jvmargs and main class mighty.ai.play.FinalNoTrumpIndependent, args OUTPUT_TSV 32. Run FinalNoTrumpIndependentSummary.mjs with OUTPUT_TSV as input. Optional third Java arg is a different starting seed and invalidates correspondence to this specific panel. Snapshot source and per-file hashes are recorded with the raw data.

This run did not use the full regression suite or replace the launcher. The new strategies remain default OFF pending the aggregate evidence.

## Results on 32 matched original hands

| Mode | Arm | Mean chips | Makes | Backruns | Same-frame changed actions | Paired delta vs A [95% CI] |
|---|---|---:|---:|---:|---:|---|
| live | A | -2.19 | 8/32 | 2 | 0 | 0.00 [0.00, 0.00] |
| live | B | -2.50 | 8/32 | 2 | 3 | -0.31 [-1.58, 0.96] |
| live | C | -2.50 | 8/32 | 2 | 0 | -0.31 [-1.58, 0.96] |
| live | D | -1.50 | 9/32 | 2 | 0 | 0.69 [-1.73, 3.11] |
| live | E | -1.50 | 9/32 | 2 | 0 | 0.69 [-1.73, 3.11] |
| trial | A | -1.06 | 9/32 | 2 | 0 | 0.00 [0.00, 0.00] |
| trial | B | -0.62 | 9/32 | 2 | 3 | 0.44 [-0.19, 1.07] |
| trial | C | -0.62 | 9/32 | 2 | 0 | 0.44 [-0.19, 1.07] |
| trial | D | 0.38 | 10/32 | 2 | 0 | 1.44 [-0.67, 3.54] |
| trial | E | 0.38 | 10/32 | 2 | 0 | 1.44 [-0.67, 3.54] |

| Arm | Prep median ms | Prep P95 ms | Explicit deadline | Explicit fallback | Different plan vs A |
|---|---:|---:|---:|---:|---:|
| A | 937 | 2,046 | 0 | 0 | 0 |
| B | 828 | 1,805 | 0 | 0 | 2 |
| C | 861 | 1,846 | 0 | 0 | 2 |
| D | 892 | 1,817 | 0 | 0 | 3 |
| E | 911 | 1,837 | 0 | 0 | 3 |

No explicit timeout/fallback is not evidence that every internal stage completed. See raw recorded unknowns and full path diagnostics.
