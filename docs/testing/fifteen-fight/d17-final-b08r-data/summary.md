# Final N5-corrected B08-R 2x2

BASE is the current personal profile (12 ON), BASE_B08R adds revised B08-R, E adds D15-R/D08-R2/N5-corrected D16/D17, and E_B08R adds B08-R to E. D13/D14 remain OFF. No runtime, acceptance threshold or default changes. Snapshot hashes and exact launch options are in snapshot.txt and current-profile.jvmargs. Files beginning engine-default-pilot are not part of this benchmark.

| Original 10s limit | Normal / 16 | Median ms | Empirical P95 ms | Expected action / 16 | Matched hand only / 15 |
|---|---:|---:|---:|---:|---:|
| BASE | 15 | 825 | 10000 | 6 | 5 |
| BASE_B08R | 16 | 292 | 3171 | 5 | 4 |
| E | 14 | 730 | 10001 | 6 | 5 |
| E_B08R | 16 | 261 | 1004 | 5 | 4 |

64 requests recorded, with 14/16 matched case sets NORMAL throughout. Only case A (19120920) changes bid, 16NT OFF vs PASS B08-R on either operations profile, all normal. Complete base/extra counts are 5/5 for BASE and E, 6/6 under either B08-R arm. E itself changes no bid conditional on B08-R. Do not infer isolated causal speed performance from single-order comparisons. B is archived C7 but user table says C8. All policies use identical archival cards; exclude B from verified agreement denominator.

Adequate fixed half logs are separate. Exact settlements intentionally prioritize changed actions and do not infer that unchanged auction choice means equal settlements.

## Adequate fixed samples, exact payouts

Adequate A–P 64/64 NORMAL and matched all 10s bid selections. BASE/BASE_B08R/E/E_B08R median 899/368/1088/449ms and empirical P95 13577/2864/16945/1194ms. Two fixed halves ran concurrently; these times are workload evidence, not a controlled comparison. All paired sample counts and candidate totals appear in final-summary.json and original logs. Observed 10s limits: B BASE HARD_LIMIT with 4/0 base/extra pairs, B E HARD_LIMIT with 3/0 (both chose 16NT), J E EXTRA_LIMIT with 6/5 (PASS). B08-R arms were NORMAL throughout.

A exact original hidden cards unchanged, start from the recorded live decision, then play to actual settlement:
- BASE: 16NT award, 17D before kitty, 18NT final, 20 points, +48 chips.
- E: 16NT award, 17D before kitty, 19NT final, 20 points, +52 chips.
- BASE_B08R and E_B08R: PASS, rival 16S award and unchanged final, own DA friend, rival 16 points, +6 chips each.
This is one exact allocation, not an expected value. Unchanged A–P actions were not exhaustively replayed.

L/N 96 completed exact internal paired outcomes (12 allocations x 2 initial routes x 4 arms): PASS total +76 and forced NT total −176 for each profile, no individual point or payout changes. This is the archived allocation panel using trial play, not an independent human opponent cohort. The combined evidence does not justify enabling B08-R by default.
