# D04-R2: direct named-A main invitation, phase 3.5

Code and unit validation: b157011, on S06-R 38fff9a. Independent option `mighty.experimental.noTrumpNamedAceAlternatives` **default OFF**. Existing `noTrumpNamedAcePromotion` remains OFF, S06-R independent. No production time limit changes, push, launcher or full regression. Other adopted options as current personal branch.

## Candidate-generation repair

D04-R had shown E's direct named CA/C6 path was missing while older D04 only generated side HA then C6. The new path is not a rank-based forced choice: use a retained 4+ card blocked main (one to three outside higher cards, an outside A, legal nonpoint low, both Mighty and Joker held). Pick one promising line and one common burial (reuse the legacy FIRST call's burial if it retains the entire relevant main/controls, otherwise keep main and natural tops and choose a bounded legal burial). This is intentionally restricted to current 16–19NT; no forced bid increase; no inference that partner holds a return. Compare distinct first-trick, named A/direct, named A/side top then main low, plus legacy autonomous baseline. Side option when an actual ordinary independent A exists. K/Q/J lines follow general blockers/length gate, not hand- or seed-specific exceptions.

`DiscardPlanExplorer` adds at most three complete plans post-dedup with distinct actions (friend, opening, second lead), no loss estimate relief and exact friend. Existing identical FIRST/CALL_TOP/SIDE actions remain deduplicated but are represented in the same sampled comparison. `PreparationPlanner` preserves legacy structural baseline and adds the alternatives to paired scoring in both sampled and live; existing evaluator uses public own13, auction and corresponding shuffled virtual allocations, real chip settlement. Existing fallback/risk proof and deadlines retained. New flag isolated in EvaluationOptions property snapshot. No changes to declarer/friend play policy. Legacy D04 still has separate subsequent-play guard, so BOTH is a distinct arm. Recursive virtual/nondeclarer structural preparation intentionally does not start nested new paired rollout, consistent with existing mechanism. The common audit separately addresses structural fallback guard paths.

E: 16NT, SA CQ CJ C10 C8 C6 HA H8 H6 JK, kitty D2 D3 S4. R2 adds CA/C6 and CA/HA→C6 to ordinary FIRST/C6 using same burial. With legacy D04 ON, same side action is already present and is not duplicated. Fixed quick 8 complete internal comparable draws FIRST total124, direct180, side96 (0 backs each); the improvement is concentrated in one allocation so existing clear-gain rule does not select direct. Existing side-only D04 and R2 are not equivalent. This is a comparison admission repair rather than a rule to always call CA.

## Matched autonomous results

Every fixture is a synthetic forced-award 16NT preparation, public own 16NT plus four passes, equal 40-chip balances; later legal contract changes allowed. Same public initial 10+kitty and previous phase3 opponent allocations for regression, external pools not inspected in decision. Representative E 128 and other 32 initial hands x4 independent allocations conditioned on their hand shapes (previously archived, not new population). Both controls missing in some independent forms as a nonactivation control. Modes: fixed sufficient-time evaluation (no deadline for research only), quick play or live actual policy. Timed probe uses ordinary clocks separately. A 95% hand-cluster interval on independent initial hands is more appropriate than treating 4 deals per hand as independent.

| fixed quick cohort | BASE | old D04 | R2 | BOTH |
|---|---:|---:|---:|---:|
| E 128 actual chips | 17.625 | 18.219 | 17.625 | 18.219 |
| E makes/backs | 84/0 | 86/3 | 84/0 | 86/3 |
| independent 128 actual chips | 19.984 | 19.266 | 21.656 | 20.719 |
| independent makes/backs | 77/4 | 77/4 | 84/3 | 82/3 |

Independent R2−BASE +1.672, paired-board 95% [-0.512,+3.856], hand-cluster [-0.67,+4.02]. Independent BOTH−old D04 +1.45 [-0.87,+3.77] cluster, old D04−BASE −0.72 [-2.05,+0.61]. No decisive general superiority. R2 only changed 4/32 fixed quick preparations: I02 direct DA D3, I21 side DA→H8, I04/I27 retained ordinary FIRST after paired comparison vs old suited/full alternative, so count candidate-generated/selected and contract changes separately. I21 demonstrates both +56 and −40 board deltas: new 16NT alternative avoids two old full failures but leaves full upside in two makes. I02 304120000 +46. I27 304370002 −28. Histories and plans in review.md.

Sufficient-time live E actual selected BASE and old D04 FIRST C6; R2 and BOTH CA direct C6. Fresh 14 complete corresponding boards (56 replay rows): BASE/D04 +34.00, R2/BOTH +32.286 (delta −1.714, paired [-3.68,+0.25]), both 13/14 makes and no backs. Fresh all 56 histories and chip outcomes exactly match respective previously archived FIRST/direct forced live results; prior complete 16 sample FIRST +34.25 vs CA direct +32.75 (−1.50 [-3.23,+0.23]) is reusable context, **not new sample nor combined with 14**. Partial interrupted next board is saved separately and excluded from summary.

## Generated forced-path diagnostics (not policy return)

| cohort | FIRST | named direct | named side |
|---|---:|---:|---:|
| E same 128 | 17.625 (84/128,0 backs) | 21.156 (91/128,0 backs) | 18.688 (87/128,3 backs) |
| independent eligible only | 18.750 (50/80,0 backs) | 19.600 (52/80,0 backs) | 18.235 (44/68,0 backs) |

Twenty independent eligible hands x4 yielded 80 matching direct/first rows; side A existed in 17 hands (68 matching side/first). Direct−FIRST E +3.531 [0.945,6.118]; independent +0.850 hand cluster [-1.256,+2.956]; side−FIRST independent matched −2.765 [-7.496,+1.967] hand cluster. The side average uses a different denominator; compare only matched 68, not the whole FIRST80 mean.

E direct return split: 14 ally dealt only one main card, cannot return main after entry; direct +17.429, same FIRST +2.571, side +16.571. 114 ally with another main card, observed main return in all on this particular fixture; direct +21.614 vs first +19.474 vs side +18.947 (3 side backruns). For independent sample the 13 no-second-main direct rows averaged +21.85 vs FIRST +22.77; 67 returnable direct rows +19.16 vs FIRST +17.97. The seat's hidden cards are inspected only after replay for this diagnostic; dealt-count >=2 is not guaranteed availability after a prior side discard. All specific rows retain the observed return count and full histories.

## Timed behavior (ordinary clock, E one cold pass, no hidden outcome selection)

Quick baseline 2.538s, R2 2.041s, same 16NT FIRST; R2 completed eight same-contract comparisons, then an unrelated contract proof was truncated. Live BASE FIRST 4.216s; R2 side-entry CA HA→C6 8.600s (five complete paired draws, direct68 vs side92 total, unlike full fixed direct choice). Old D04 side 10.345s; BOTH side 10.236s. Existing risk proofs and wall-clock checks can make total preparation exceed initial internal selection budget; no clocks altered here. CPU/JIT and concurrent separate audit compilation mean a single timing probe is diagnostic only, not speed benchmark or timeout frequency. Timed live sample-prefix sensitivity is a reason to keep experimental OFF; full 8 paired draws can produce different path than early 5. B08 integrated study will measure practical effects.

## Reproduction

Compile D04RReplay.java, D04R2Replay.java, D04R2PathReplay.java from d04r-data and d04r2-data against engine/build/classes/java/main with Java17; use classpath outputs/d04r2;engine/build/classes/java/main. Run D04R2Replay with `quickfixed 0 1 128`, `quickfixed 1 33 4`, `livefixed 0 1 16` (fresh prefix stopped after 14 complete), `livefixed 1 3 1`; fixed JVM argument -Dmighty.verification.fixedDiscardSample=true. Run D04R2Replay quick/live 0 1 0 without fixed flag for traces. Path replay args 0 1 128 and 1 33 4. Output raw TSV in d04r2-data/replay-raw.zip, summarized with SummarizeD04R2.ps1 and ReviewD04R2.ps1. Selected JUnit 10/10 (D04-R2 new3, D04 old2, S06-R2, defaults3), bridge policyParity and decisionStatusCheck PASS. Pinned b157011 compiled classes used for timed/remaining live while separate audit undertook own code changes.

**Recommendation: leave R2 OFF for integration testing.** Candidate availability is repaired and actual pair comparison verified; neither direct forced selection nor broad default activation established. Continue independent combined study and common fallback invariant audit without changing B08-R2 bid rule.


Fresh independent live check I01/I02, one matching allocation each: all four arms +22 average, one make, no backrun. I01 R2 side A instead of FIRST, same settlement on that allocation; I02 all choose 20D FIRST. Too small for any population inference. This is 2 new live comparisons, not the eight from the phase3 archive.

Generation/adoption: 17/33 fixed quick initial hands (including E) had at least one actually new action after dedup, 37 new complete candidates total. Direct/first representative groups were eligible on 20/32 independent forms (including old equivalent actions). R2 autonomously chose newly labeled direct or side on 2/32; four plans changed overall. Fixed-clock-disabled preparation times across E+32: BASE median 836ms/P95 10.78s; R2 median 1147ms/P95 13.98s; old D04 median 843ms/P95 16.78s; BOTH median 1110ms/P95 15.03s. These are research-cost timings, not production timeout rates. Fresh live preparation timing only three forms; raw times saved separately. The timed E evidence is limited to one pass per arm. Actual selection changes and all-seed outcomes must be jointly considered; no statistical confirmation of broad profitability.

Common audit later confirmed a separate risk-fallback invariant and added narrow protection in 69ba489. This report and simulations use b157011 classes; subsequent integrated validation must use the updated revision.