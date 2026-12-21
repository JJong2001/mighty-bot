# E04A paired burial-only anchor check

Engine baseline: personal strategy `ef8ce8f` (fixed plans replayed through the normal RoundState/RoundService after the two scheduled leads). This is an investigation, not a recommendation to switch the default preparation.

- A (bury ♥K): bury ♥4 ♥K ♠J, retaining ♦8.
- B (retain ♥K): bury ♦8 ♥4 ♠J, retaining ♥K.
- Both: same initial 10 and kitty, same public auction (rival seat 1 bids 16♦ and passes to 16NT), final 16NT ♣A friend, ♦A and conditional ♣4. All other decisions made by the same live policies. The compared difference is **which side card is kept**, not a pure estimate of ♥K itself.
- `fixed128`: the original E01 shared allocations. B is re-executed and checked against all 128 E01 score/payoff/trace rows.
- `fresh128`: same declarer/kitty, new opponent allocations, seed `175014820404`; retain a deal only when the engine's public-auction sampling model calls seat 1's 16♦ genuine. Reject duplicate allocations, including the original fixed128, D05 conditional32, and E02's prior redraw64. This model-conditioned sensitivity bank is not a set of independent declarer hands or human auction histories.
- No hidden opponent cards enter any live decision. Actual chips are the configured 40-seat chip projection; nominal chips are reported separately. 95% paired t intervals use the 128 common deals in each bank.
- `entry` means the named friend won the trick on which ♣A was revealed. `recovery` is the first later declarer trick; `direct_return` means the friend led that recovery trick, not necessarily that it occurred immediately after entry. Backend rules can finish a round with a valid setting, so some retained cards need not be played.
- Reproduction: compile `E04ABurial.java E02Anchor.java D05.java D04EnvironmentReplay.java` against engine classes using JDK 17. Invoke `java -cp "<study classes>;<engine classes>" mighty.ai.bidding.E04ABurial both 128` from the repo root. Parse with `node docs/testing/fifteen-fight/e04a-summary.mjs <replay.tsv> docs/testing/fifteen-fight/e01-data/external-live128.tsv`.

## Mechanism examples from fixed replay

- #27: A +28, B −24. Both have ♣A entry and Joker recovery on tricks 2 and 3. A leads ♦8 on trick 4 for a winner after the first diamonds. B instead runs clubs, leads ♥K into an opposition ♥A and spends Mighty recovering; the remaining ♣K then takes the lead, and opposition cashes more winners.
- #123: A −24, B +36. Both have ♣A entry on trick 2. On the ♣2 return, A uses Joker, while B wins with ♣8 and can spend Joker declaring clubs next to extract another club. The preserved ♥K itself never wins. This route shows that deleting/keeping a side card changes live special-card allocation even when ♥K does not directly cash.

## Results

| Paired bank | Bury ♥K actual / made | Keep ♥K actual / made | Keep minus bury, paired 95% CI | Keep W/T/L | Backruns |
|---|---:|---:|---:|---:|---:|
| Fixed E01 128 | +27.78 / 115 | +29.22 / 114 | +1.44 [−0.94, +3.82] | 38 / 48 / 42 | 0 / 0 |
| Fresh conditional 128 | +30.22 / 118 | +31.50 / 119 | +1.28 [−0.99, +3.56] | 37 / 50 / 41 | 0 / 0 |

Actual and nominal averages coincided in these 16NT arms. Mean points, bury → keep: **17.55 → 17.96** (fixed), **18.02 → 18.30** (fresh). Worst settled board improved from −36 to −32 in each bank, but the worst *paired* regression was −52 fixed and −60 fresh. Mean loss among failures: −23.08 → −11.43 fixed and −18.40 → −12.44 fresh. Failure groups differ and the conditional means are descriptive, not paired effect estimates.

Both routes entered through the ♣A winner and reclaimed lead on a friend-led trick in 127/128 in each bank. Recovery lag decreased from 2.00 to 1.63 tricks fixed and 1.90 to 1.53 fresh. ♣A friend had two or more tricks 77→50 fixed and 92→58 fresh. ♥K won 19 fixed / 26 fresh, and was itself first recovery zero fixed / one fresh. These are downstream operating differences, not evidence that ♥K intrinsically recovers lead. Preserve distinct legal burial alternatives for comparison; these two banks are not enough to change the default or hard-code retention.
