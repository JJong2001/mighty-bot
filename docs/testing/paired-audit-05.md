# Mighty remaining failures: legal paired play, batch 05

Scope f0157ec onward, tests/docs only. IDs are the archived CSV line numbers.
Pairs compare acting-player chip settlement (five seats at 40, no pot) under
the same public auction, played cards, acting hand, buried cards and normal
play after the forced decision. A wide sample reshuffles the other holdings,
rejects duplicate deals and assignments unable to reproduce the public prefix
or the observed role. Results describe scenario-specific comparisons, not
unconditional performance or universal policy rules.

| Archive | Forced left vs right | Left better / tie / worse | Total left minus right, chips | Assessment |
|---|---|---:|---:|---|
| 34 | C5 vs SA | 15 / 11 / 6 | +47 | Confirmed engine discrepancy; both win now, cheap trump keeps Mighty. |
| 55 | H9 vs D2 | 10 / 4 / 18 | −58 | Pending; near-neighbor sample 0 / 0 / 16, −162. Inferred ally ownership is not certainty. |
| 66 | D6 vs SQ | 7 / 22 / 3 | +56 | Restore missing 16D→17NT contract history; protect DA without banning sacrifice of one low diamond. |
| 71 | HA vs CJ | 8 / 12 / 12 | −27 | Pending; near-neighbor sample 11 / 5 / 0, +11, reverses on wide deals. |
| 80 | D6 vs DK | 2 / 28 / 2 | 0 | Accept either ordinary diamond that keeps the declaring side's secured trick; never require spending Mighty. |
| 83 | S10 vs S3 | 19 / 11 / 2 | +272 | User's last-seat point-preservation principle applies to this deal. |
| 84 | SQ vs S8 | 19 / 13 / 0 | +344 | Same control structure, only higher SK outside. |
| 85 | SK vs S2 | 31 / 1 / 0 | +540 | Same structure; SA is ordinary trump in spades, DA is Mighty. |

#38 removes an exact HA helper assertion from a synthetic 20NT start with four
uncontrolled side lows (D2 D3 S3 S4). The test assumed the contract without
proving the route or showing why HA must precede finding the named Mighty.
All four separate 17–20NT side-winner/transfer cases remain and pass.
The cards and contract are not physically illegal. #37 and #49 still need
credible replacements or more evidence; do not close them by analogy.

## Supplemental handoff FRIEND-SECURED-RUFF (#34)

- From engine: gradlew.bat testRegression --tests "*friendSavesMightyWhenAnOrdinaryRuffSecuresThePoints" --offline.
- Auction starts at seat 1: 13S / seat 2 15S / seat 3 16D / seat 4 17C /
  four passes. Declarer seat 4 calls SA. Trick one seats 4/0/1/2 play
  H2/HA/H3/HQ. Friend seat 3: C5 CQ C8 DJ D7 D10 SA JK S2 D4.
- Both non-point clubs and SA secure the trick at last seat. Expect a low
  club ruff that preserves both specials; actual SA. TurnTrace identifies
  RulePlayPolicy.openingMightyResponse (line 547), no later revision.
  Do not generalize to a possible overruff behind or no cheap secured ruff.
- The independent diagnostic rotates seats without changing order or the
  auction. The original test retains the exact archived observation; the
  complete deals are comparison evidence, not additional policy inputs.

## Verification and impact

Targeted policy execution: 12 cases, 11 pass, the expected #34 red. Selective
replay diagnostics pass and expose raw paired counts. The longer diagnostics
are in Experimental and excluded from the everyday Regression group, but
available in Full. No Full run and no engine changes. Original 11 handoff
cases are untouched. One engine issue, five revised expectations and one
removed unsupported oracle reduce the unresolved count from 54 to 47.

Later settlement correction: rows #83–85 were declared solo. See
[batch 07](paired-play-and-diamond-recovery-07.md#earlier-arithmetic-correction)
for the actual solo chip amounts. Win/tie/loss counts and verdicts are unchanged.