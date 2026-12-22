# Combined profile study

A production-class snapshot was copied before the first timed run (hashes in snapshot.txt). Later source edits do not enter these runs. Each JVM explicitly enables only the identified experimental profile flags. The four standalone profiles and the combined arms are not new defaults.

Representative unchanged 10-second public auctions completed twelve calls. D (17501482), L (17788542), and N (19465379) all selected PASS under BASE, COMBO, COMBO_B08R and ended NORMAL. A (19120920) reached HARD_LIMIT in all three: BASE, COMBO chose 16NT, COMBO_B08R PASS. Counts were 1/0, 4/0, 1/1 completed base/extra pairs, respectively. Clock-limited results are reported separately, not as full evidence for strategic preference. Raw rows describe CPU/load-specific executions rather than a benchmark of causal speed improvement.

The master seed-loop preserves original ordinal identities. Decline ordinals are recorded and not forced; conditional ordinals use provisional 16NT rather than an unstated user contract. Unspecified ordinary trump denominations use the longest own suit as a research fixture, not claimed to be the user's exact bid. Sampled preparation differs from live preparation, so they are recorded separately. A configuration without any matching production trigger may yield identical results; that is not standalone proof of safety or added utility.

Master 24: 20 played hands (4 declines noted, not forced); 448 completed games, no errors. For the 20 sampled-preparation outcomes, COMBO actual paired gain +0.40 chips [−0.94,+1.74], lightweight +0.00 [−0.61,+0.61]; 9/20 successful both. D16 alone sampled actual +0.60 [−0.66,+1.86]. For 12 eligible fixed NT hands, COMBO actual +2.00 [−2.40,+6.40], lightweight +2.33 [−2.80,+7.47], 2/12 success both; this effect comes from D08-R2. Hand-level paired t intervals. B08-R was not activated by construction in the post-award control.

L/N exact lightweight: 168 completed outcomes (12 original allocations × 2 initial routes × 7 profiles); all PASS totals +76 and all forced NT totals −176. No individual payout changed. This earlier pinned build predates conservative follow-up D16 and D08-R2 refinements; do not label as final-head testing.

Fixed A–P pilot case A completed all seven arms: BASE, standalone, COMBO at 16NT; COMBO_B08R at PASS. All NORMAL, unlike the load-contended 10s case. Fixed panel proceeded toward B and should be read only to the last complete matched group; raw rows distinguish unfinished cases.

| Paired endpoint | Independent hands | COMBO minus BASE, chips per hand | 95% interval |
|---|---:|---:|---:|
| Sampled prep / live play | 20 | +0.40 | [−0.94, +1.74] |
| Sampled prep / trial play | 20 | 0.00 | [−0.61, +0.61] |
| Fixed NT prep / live play | 12 | +2.00 | [−2.40, +6.40] |
| Fixed NT prep / trial play | 12 | +2.33 | [−2.80, +7.47] |

A–P adequate panel stopped intentionally after 14 complete calls: A and B × all seven flags. B all NORMAL / 16NT. Also preserved one C unmatched D17/PASS row, excluded from comparisons. This snapshot predates the D16 one-blocker guard and R2 stale-Joker refinements; hashes record the exact compiled inputs. Do not assume final strategy parity at those boundaries.

Harness: compile D17StudyProfile.java, D17HandMatrix.java, D17LnMatrix.java, D17B08RMatrix.java against the engine classes. JVM properties `mighty.study.d15r=mighty.experimental.declarerFriendWinnerYieldRefined`, `mighty.study.d16=mighty.experimental.declarerNoTrumpSideLoss`, `mighty.study.d17=mighty.experimental.noTrumpLongMainFullReturn`. D17HandMatrix args: output TSV, 24, optionally ordinal CSV; D17HandMatrixSummary.mjs TSV emits paired statistics. D17LnMatrix args: ln-internal-fixtures.tsv, case ID CSV, profile CSV, trial|live|decision. D17B08RMatrix args: rebid-paths-33.tsv, b08r-user-hands.tsv, 0, 10 or 60, profile CSV, case CSV; use mighty.study.d17b08rDecideOnly=true and add mighty.verification.fixedAuctionSample=true only in adequate run.

Master changes attributable to only two original seeds in the combined profile. Ordinal 8 / 2076122314: fixed NT −60→−36 actual, −60→−32 light (D08-R2); sampled prep −32→−36 both. Ordinal 15 / 2076122430: sampled actual −20→−8, light −12→−8 (D16). No 2494 payout change in this matrix. This is preparation sensitivity, not broad R2 superiority.

Five-hand live-preparation subset (ordinals 2,8,12,18,20): 140 complete outcomes, no errors. COMBO live prep/live replay +6.40 [−14.25,+27.05], COMBO_B08R −0.80 [−3.02,+1.42]; both 2/5 makes unchanged. The first had one differing plan while the second had zero. B08-R cannot activate after the award in this comparison, so separate timed preparation selections must not be credited to B08-R. Both combined arms in live prep/lightweight replay −0.80 [−3.02,+1.42], 2/5 makes. No claims of improved observed completion time.
