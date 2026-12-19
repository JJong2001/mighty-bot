# Mighty milestone 08: high no-trump candidate admission

Base f0f553d. Seven archive rows finalized, 28 still open. No engine source,
bot, launcher, Full suite, merge or push. Forced operating arms test legality
and actual settled 40-chip results on the same 20 deals. The observed enemy
16C bid used in rows 43–46 was kept public; opponent hands were not filtered
on willingness to offer it. Chip effects are scenario evidence, not a rule
to choose high no-trump or a confidence guarantee. Final candidate ranking
must remain free to choose a better live route.

| Archive | Tested operating route vs live | Better / tie / worse | Chip difference | Disposition |
|---|---|---:|---:|---|
| 41 | 16H award + low diamond kitty → 17NT, SQ friend vs live 18S DA friend | 19 / 0 / 1 | +308 | Missing candidate; before-kitty claims unchanged |
| 43 | 17NT with low diamond kitty, SQ friend vs live 19S DA friend | 13 / 0 / 7 | +188 | Widener, not finalized in this batch |
| 44 | H4 kitty, 20NT with SQ friend vs live 19S DA friend | 16 / 0 / 4 | +926 | Missing candidate |
| 45 | S9 kitty, 20NT with SQ friend vs live 20NT first-trick friend | 8 / 12 / 0 | +800 | Missing exact operating route; the denomination itself exists |
| 46 | C2 kitty, 17NT calling CA vs live 20S DA friend | 12 / 1 / 7 | +552 | Missing candidate; 17NT no-friend is not equivalent |

All use original ten cards SA SK S5 S3 D10 HA HK HQ H2 JK. In row 41
the prior award is 16H and there is no opponent club signal. Rows 43–46
use 17NT award and opponent 16C signal. Exact three cards from the kitty
are D2 D3 D4 for 41/43, D2 D3 H4 for 44, D2 D3 S9 for 45, D2 D3 C2
for 46. The constructive route buries D10 D2 D3, retains the long hearts,
and calls the spade queen with S3 unless the C2 kitty provides the CA call
and the C2 opener. In 44 the paired witness requests heart return; in 45
it requests spade return. This does not require the old exact order of
both published return signals.

First verified loss is at output of DiscardPlanExplorer.explore before any
timed ranking. It returns no candidate in the expected denomination for
41 and 44; for 45 it returns only first-trick friend and buries H2; for 46
it offers only a no-friend concede route that buries C2. Investigate per
hand and route rather than relax all 20-level gates. Reproduce from engine:
gradlew.bat testRegression --tests "*HighNoTrumpTest.plansFromActualKitty" --tests "*HighNoTrumpTest.convertsOnlyBeforeTakingKittyWithJokerAndNoMighty" --offline.
All four new targeted candidate guards are red as expected. The untouched
row 43 also remains red in this run. Replay:
gradlew.bat testExperimental --tests "*PendingPreparationComparisonTest.comparesTheHighNoTrumpKittyVariantsWithTheirOriginalAward" --offline.

Other finalized cases:
- #12: same auction fixture is no longer forced to reach the exact 20NT
  result under a wall-clock choice budget. Test actual publication legality
  at each phase and terminal settlement without forcing a policy choice.
  Existing deterministic handoff-order and top-cashing checks remain.
- #32–33: the 18NT fixed SQ/HQ friend arms had lower total chips than
  viable live alternatives in the prior matched study. Keep own ace
  controls, outside named-friend legality / retained first-trick opening,
  and phase-legal contract. Do not force those exact honors or a final
  denomination from the public bid alone. Adjacent user-adjudicated #31
  is untouched and remains red.

Selective evidence: the rewritten #12 passed; #32 and #33 passed; #31
remained red. Both preparation comparison methods ran successfully
(2m28s combined) before the additional candidate guards were added.