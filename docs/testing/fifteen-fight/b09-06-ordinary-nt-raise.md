# B09-06: inexpensive no-trump raise requires evidence, not a penalty

## Audit and implementation

Base e754abb, experiment 0f5ffc9. The three phase-one options are explicitly enabled together for B and C; A leaves them off. B09-06 is an independent default-OFF option `mighty.experimental.noTrumpOrdinaryRaiseProof`. No live timing constant, card threshold, bidding policy, executable, or external strategy default changed.

- Discard exploration already generates separate purposes by contract and retained cards. Live ranks the currently awarded denomination/level first, compares candidate simulations on the same hidden-deal samples, and averages actual seat settlement. Its broad screen caps samples at 8 and permits a switch at only 3 complete pairs. A prefix can be misleading; no complete pairs falls back to first plan.
- The existing B09-05 marker requires an independent 24-pair confidence-bound and tail check for double-blocked NT rises. A Q-top spade long suit (NT Mighty excluded) only has one ordinary outside high blocker. Two side waters do not by themselves trigger that marker. The equivalent club has two blockers, and was already guarded. The old lightweight structural selection could publish a same-denomination rise without pricing its actual loss distribution.
- Reuse the existing risk-confirmation path for ordinary NT-to-higher-NT (excluding 20NT); retain current on incomplete confirmation. A fully controlled holding with both specials and every ordinary card a natural top does not need the added confirmation. Suit conversion and full NT are not suppressed. This is a route-level marker, not a ban or arbitrary expected-value deduction. Compensation for points, actual chips, failures, and friend wins already lives in the paired simulations.
- The cheap unconfirmed sampler retains a current-contract candidate rather than publishing an unpriced rise. Confirmed sampling adds the most promising ordinary-NT raise as an explicit independent candidate; it uses existing bounded paired proof and no extra sample budget. Stateless compareContracts also reuses the proof on ordinary same-multiplier raises. The live risk proof keeps its existing 24 paired outcomes and gain confidence check.
- The user-supplied payoff schedule is correctly represented by actual settlement for a named friend without balance shortage: +4 benefit when both make, −28 when exactly 16 points makes current but sets 17, −4 at 15, etc. Different preparation plans can change the number of points taken, so just resettling one completed trajectory is insufficient. Compare actual plays with distinct friend/opening/burial plans.

## Matched experiment

Harness B0906Replay.java. Five seats, equal 40 chips, no pot; current legal award 16NT except I5/I6 17NT. A/B exact user-style retained ten cards + synthetic D234 kitty. Eight additional constructed, legal independent hand shapes I1–I8 (not natural auction samples), independent allocation seeds, 16 deals per hand. First action comparison is post-kitty only, award held equal. Policy arms A (before phase one), B (phase-one adoption), C (B plus B09-06); hold/rise/suit use *independently selected exact-contract sampled preparation*, not one shared forced burial. Raw replay includes every initial hand, kitty, resulting discarded cards, named friend, trick transcript, actual and nominal chips. It does not establish that the exact-contract sampled preparation is the globally optimal live preparation.

Fixed research clock for confirmed sampled selection (not production timing alteration), lightweight play; 64 representative and 128 independent matched trials completed. Live time-limited A complete 32; B first sixteen completed before parallel research was stopped due to CPU contention; B partial is **not** a full 32 and no missing rows are scored. Fixed research clock live selection (no external plays) completed A/B/I1; rest stopped. No full-suite or package operations.

| cohort | pairs | A/B/C actual mean | exact stay | exact raise | exact suit | made A/B/C | made stay/raise/suit | backruns A/B/C | backruns stay/raise/suit |
|---|---:|---:|---:|---:|---:|---:|---|---:|---|
| user A/B (fixed quick) | 64 | 8.8125 | 8.8125 | 8.625 | 3.4063 | 31 | 31/31/21 | 4 | 4/5/1 |
| separate I1–I8 | 128 | 28.0625 | 29.0938 | 23.1875 | 5.4375 | 74 | 77/68/53 | 1 | 1/4/1 |
| I1–I8 excluding I7 solo ceiling | 112 | 9.2143 | 10.3929 | 3.6429 | -0.4286 | 58 | 61/52/37 | 1 | 1/4/1 |

Fixed quick A/B/C settle identically on all 192. Their selected contracts also match (stay). No causal adoption benefit established by this cohort. Hold vs rise paired differences on the eight independent hand means: −5.906 chips, cluster t 95% CI [−14.895,+3.083]. I7 is no-friend with actual payout ceiling of +160, and is separately shown instead of interpreting high pooled averages as a typical named-friend result.

Representative per-hand exact hold vs rise:
- A ♠QJT864 ♥A86 Joker: +9.875 vs +9.375, gain −0.50, paired approximate 95% CI [−2.51,+1.51]. Both make 16/32, backrun 1→2.
- B ♣QJT864 ♥A86 Joker: +7.75 vs +7.875, gain +0.125, CI [−1.21,+1.46]. Both make 15/32, backrun 3→3.
- I4 ordinary club development −7.00; I5 17NT to 18NT strong diamond/side plan −8.50 (16→11 makes); I6 declared solo −31.00 (3→1 makes). I2/I3 show +1.00, not clear risk-free superiority. Individual matched intervals and positive/negative sum of chips are in summary.csv. Fixed hold made/raise set 9/192 (all independent); some losses are contract-conditioned play differences, not merely exact-point threshold crossings.
- Live A (cold/concurrent CPU time) auto A/B/C selected 16NT / 17NT / 18♠, means +7.625/+2.50/+3.0625; C−B +0.563 CI [−15.42,+16.54]. B selected H6 opening whereas A/C selected HA. On fixed research clock A/B/C all selected 16NT with identical HA→S4; this identifies screen prefix/warmup as a confound, not evidence that the new marker caused the change or that phase-one play necessarily worsened it.
- Live B first 16 pairs: A/B/C 16NT, +19.50; exact rise +17.00, −2.50 CI [−9.40,+4.40], exact suit +7.875. Fixed research clock A/B/C also stay. Live I1 selection fixed all 16NT. Full live independent coverage deferred to combined experiment. Measured plan times in plans.csv include cold JVM and concurrent CPU pressure; do not claim per-strategy speed differences from them.

## Examples and scope

The biggest forced rise gains and losses are in raise-extremes.json, including:
- I6 quick seed 241808383 −48→−16 (+32), no-friend; 241808391 and 241808394 +128→−16 (−144 each), 241808398 −48→−144 (−96). These are no-friend, not +4 named-friend situations.
- A live seed 232577449 −60→−36 (+24), 232577466 +28→+44 (+16). B live 232581544 −8→−60 (−52).
- I5 quick seed 241804288 +32→−4 (−36), named Mighty. 17NT → 18NT and side/main operation changes can matter materially. Exact hands, kitty, discard, friend, opening and all trick records are retained rather than claiming the worse hidden deal itself proves a decision error.
- C-vs-B extremes.json is largely live A timing/policy selection confounding; fixed C never materially changes the selected preparation. No new unconditional fallback should be inferred.

## Tests and recommendation

New selective JUnit test OrdinaryNoTrumpRaiseProofTest: 3/3 passed including a single-blocker marker, non-applicability to suit/full or fully controlled holdings, and expired-proof fallback via live, stateless, and cheap preparation APIs. Existing double-blocker tests passed. Combined 14 selective tests yielded 13 pass and 1 prior time-sensitive live suited-to-NT test (expected 17NT, selected 16 clubs) under CPU contention with new flag OFF; it requires isolated baseline/combined retest, not an expectation change. No full regression run.

Recommendation **OFF pending evidence**: the additional gate represents the user's risk asymmetry without subtracting risk twice, yet fixed adequate-clock A/B/C already retained both representatives and all independent cases. Confirm that the option actually helps at real-time clock, isolated from prefix variance, before adopting. No point/rank/seed forcing. The ordinary NT raise may still win an independent comparison; the existing full-NT and suit-to-NT proof paths stay intact.
