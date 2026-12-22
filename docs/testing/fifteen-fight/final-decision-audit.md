# Targeted no-trump intervention audit

This supplement is separate from the fresh-auction and broad hand studies. The 32 historical source decks come from `d15-r-archive32.tsv`: the first 32 originally screened 13-card holdings with both specials and a 4+ ordinary main suit. They are not a representative sample of live auctions. Use the same legal fixed 16NT preparation for each arm on each deck. Seeds 2076122314 and 2076122494 use the archived sampled preparations documented in their individual reports. All seats except the declarer run unchanged policies.

The data distinguish a complete autonomous policy run from a first-decision intervention. The latter applies the option at the first point where the full arm chose differently in the same view, then returns to baseline. Non-target actor actions are never forced. Switching thereafter measures later policy dependence, not the abstract value of a named strategic idea. Each exact run contains the full legal sequence, actual immediate chips at the common 40-chip table, points, make/backrun flags and sampled wall timing. The clock field is only diagnostic: the fixed-order probes share one JVM and are not a controlled latency comparison. No additional rollout was introduced by the play options.

Compile `D15RReplay.java` and `FinalDecisionPointReplay.java` against engine main classes. Run:

    java -cp "<scratch classes>;<engine main classes>" mighty.ai.play.FinalDecisionPointReplay docs/testing/fifteen-fight/d15-r-archive32.tsv output.tsv
    node docs/testing/fifteen-fight/FinalDecisionPointSummary.mjs output.tsv

Class snapshot used: final D16 SHA-256 D88F2E61D82EBA05226C56F3AF80BA59871A43AF3BF5EEFA297049A16A604A93, RulePlayPolicy SHA-256 4189DB212A6592C92D81E1E78B2D148588360957FD697C0834EDAB7A6CDF1299. Arm 0 D15-R, 1 D08-R2, 2 D16, 3 legacy D15; -1 baseline. FALSE=full, TRUE=lightweight. FIRST_ONLY records follow-up results, and only exists after an observed decision change. They are not independent additional samples.

D17 is a preparation candidate and cannot activate in this fixed-preparation play cohort. It requires an actual named side entry, legally reachable 20NT, both specials and an eligible main. It does not assume the friend returns the stated suit or force 20NT: see `LongMainFullReturn.trial`, `DiscardPlanExplorer` and `d17-preparation.md`. Exact 2314 supports candidate inclusion (+80 from the forced plan vs ordinary 16NT -28), not standalone selection/default promotion. On 2494 the legal D17 option scored +80 but 17NT solo +160, establishing why both routes must survive candidate generation. Keep baseline and D17 paths distinct; a broad zero selected count cannot establish either invalidity or safety.

## Matched results

320 base/whole-policy games plus 34 first-only interventions. Changes count
decks with at least one autonomous choice difference. All arms retained
10/32 full and 9/32 lightweight contracts made; no backruns in any arm.

| Option | Path | Changed | Chip-changing | Mean paired chips (95% interval) |
|---|---|---:|---:|---:|
| D15-R | Full | 3/32 | 1/32 | +0.125 [-0.13,+0.38] |
| D15-R | Lightweight | 3/32 | 1/32 | +0.250 [-0.26,+0.76] |
| D08-R2 | Full/lightweight separately | 1/32 | 1/32 | -0.125 [-0.38,+0.13] |
| D16 | Full/lightweight separately | 0/32 | 0/32 | 0.000 observed, no matching intervention |
| D15 legacy | Full | 13/32 | 7/32 | +0.375 [-2.45,+3.20] |
| D15 legacy | Lightweight | 13/32 | 8/32 | +0.125 [-2.65,+2.90] |

- D15-R: seed 2494 kept H6 and +40 in both paths (same as BASE);
  legacy chose C5 and +28. The first-only legacy action also gave +28:
  the ordinary discard itself caused the loss, not whether to yield.
  On 2319, all-policy/first-only/base were -20/-16/-24 full, and
  -16/-16/-24 lightweight. Repeated yield can have an opportunity cost
  even though the first intervention was beneficial. The narrower
  policy should preserve existing safe discards rather than copy legacy.
- D08-R2: only 2314 changed, from Joker to Mighty on the first intervention;
  the whole arm and first-only both returned -32 rather than -28, one
  fewer team point. The holder of both CK and CJ was allowed to play CJ
  without parting with CK. That is accepted distribution risk; do not
  encode case-specific rules or infer either ownership in production.
  These data neither justify default activation nor disprove the route.
- D16: this archive does not reach an eligible changed decision. Zero
  observed effect is an exposure warning, not a negative strategic verdict.
  Interpret N5 and independently sampled N5-like opportunities separately.
- D17 remains a candidate-only assessment; do not score this play cohort
  as 32 rejected opportunities. No candidate generates benefits unless
  real prep evaluation considers it and can prove its improvement.
