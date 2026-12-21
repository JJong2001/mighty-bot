# D15 / D08-R: fixed and autonomous return replays

Harness: `D15ReturnReplay.java`, package `mighty.ai.play`. Compile against
`engine/build/classes/java/main` into a scratch directory, then run
`mighty.ai.play.D15ReturnReplay historical combo 32 0,1,2 both` or
`mighty.ai.play.D15ReturnReplay fresh combo 64 1,2 both`. Arguments after
`both` optionally limit an allocation and select the #18 fourth-trick
probe; use `live 18 SPADE` in place of `both` for that diagnostic.
Prefix 0 fixes C3–D5–C7–CQ–C8 and C10–H6; prefix 1 fixes only the
first trick; prefix 2 fixes 16NT, burial, and first-trick friend, with
autonomous play from the opening lead. No forced choices belong to
the play policy. The four arms in order are A neither, B D08-R only,
C D15 only, D both. Options apply to declarer decisions only.

The historical random generator and known-card layout are preserved.
Fresh seed 78286917331 observes only first-trick card ownership and
seat 1's proven void; C10, H6 and seat 4's next-round void are not
conditioned on. Fresh canonical allocations are distinct from each
other, historical 32 and exact L6. All replays share the same opening
ten, kitty and 40-chip equal balances; this is not independent evidence
across starting hands. `live` invokes `RulePlayPolicy.choose`;
`trial` invokes `chooseForContractTrial`. `DEAL` and `trace` are
offline diagnostic outputs, not play inputs.

## Legacy reconciliation

Independent replay reproduced the historical table (excluding exact
L6): forced second-trick 15/32→9/32 and +220→+44 chips (−5.50/board);
autonomous return 10/32→8/32 and 0→−32 chips (−1.00/board).
The saved handoff's 11 actual K returns show 2/11 makes (−28/11),
7/11 (+180/11) when forced to duck K, and 10/11 (+316/11)
when forced to duck K and a later eligible J. These are forced
diagnostics, not D15 performance.

## Allocations 6 and 18

- #6 autonomous return: ♣K is returned; A/B cover with ♣A, C/D
  yield ♣4, yield the next ♣J with ♣9, then take ♣10 with ♣A.
  All four make 20 and +40. This is not the earlier forced-C10 −52-chip
  counterexample.
- #18 autonomous return: ♣J is returned while ♣K remains at large.
  A/C take ♣A and make 18 (+32); B/D take Mighty and make 14 (−8).
  D15 abstains because this is not publicly secured. A/C spend Mighty
  in T3 then designate Joker clubs in T4, removing the opposing ♣K.
  B/D already removed ♣K under ♣A at T3 but still designate clubs in T4.

  Keep the Mighty recovery and all choices except the T4 lead:
  Joker ♣ 14/−8; Joker ♠ 20/+40; Joker ♥ 17/+28; Joker ♦ 16/+24;
  ordinary ♣9 14/−8. Full policy chooses all following cards anew.
  The counterfactual demonstrates that the follow-up suit decision can
  cause the loss in this specific allocation. It does not establish an
  information-legal rule that spades must be selected, nor justify
  changing D08-R on the basis of this single hand.

## 2×2 results: historical 32 excluding exact L6

Cells show chip sum (made contracts), in A / B / C / D order. No backruns.

| Entry | Engine | A | B | C | D |
|---|---|---:|---:|---:|---:|
| Fixed through T2 H6 | Full | +220 (15) | +44 (9) | +220 (15) | +44 (9) |
| Fixed through T2 H6 | Cheap | +216 (15) | +44 (9) | +216 (15) | +44 (9) |
| Fixed T1 only | Full | 0 (10) | −32 (8) | +396 (19) | +364 (17) |
| Fixed T1 only | Cheap | −4 (10) | −32 (8) | +304 (17) | +276 (15) |
| Fixed preparation, all cards autonomous | Full | −272 (6) | −272 (6) | −272 (6) | −272 (6) |
| Fixed preparation, all cards autonomous | Cheap | −152 (6) | −152 (6) | −76 (8) | −76 (8) |

Once T1 is allowed to change, the return experiment loses considerable
coverage despite D15 changing the trace in nine full / ten cheap boards.
The unclipped return gain is conditional on reaching the given public
prefix and cannot be used as the expected improvement of all bids.

## Fresh 64, initial D15 implementation

Same hand and legal first-trick prefix, independently reallocated as
specified above. Raw paths are in `d15-return-data/`. Here changed
counts compare the complete public card/action trace to A, not the
number of direct hook interventions. These results describe the
initial implementation, prior to any later scope-narrowing change.

| Entry | Engine | A | B | C | D | Changed A/B/C/D |
|---|---|---:|---:|---:|---:|---|
| Fixed T1 only | Full | +680 (32) | +660 (31) | +936 (39) | +916 (38) | 0/12/41/53 |
| Fixed T1 only | Cheap | +680 (32) | +656 (31) | +844 (36) | +820 (35) | 0/12/41/53 |
| Fixed preparation, all cards autonomous | Full | −184 (17) | −184 (17) | −88 (19) | −88 (19) | 0/0/18/18 |
| Fixed preparation, all cards autonomous | Cheap | +136 (21) | +136 (21) | +140 (21) | +140 (21) | 0/0/19/19 |

Backruns: 0 in every arm. For the fixed-T1 full group, C−A is +4.00 chips
per board (paired 95% t interval −1.38 to +9.38); D−A is +3.69
(−2.20 to +9.57); B−A is −0.31 (−2.66 to +2.03). Pooling all
declarer choices in the fixed-T1 group, median/P95/max milliseconds:

| Engine | A | B | C | D |
|---|---|---|---|---|
| Full | .351/2.726/81.102 | .334/1.915/55.165 | .354/1.597/25.765 | .326/1.486/16.860 |
| Cheap | .343/1.592/29.791 | .310/1.333/45.265 | .322/1.866/12.316 | .318/1.353/20.063 |

These timing summaries are descriptive for the resulting paths, rather
than matched controlled measurements of hook overhead.

### Worst new losses

- #52 (D15 alone, initial version): +28/17 to −12/13. The friend leads
  ♦A at T2; no one contests the winner in either arm. Baseline discards
  ♥4; D15 switches to ♣4. Later, with the same ♣J return, both immediately
  cover with ♣A and proceed through Mighty and Joker clubs. The lost
  ability to shed ♥4 leads to a different finish: the defense takes T8,
  T9 and T10 rather than T9/T10 only. This is a changed discard, not an
  attempted friend overtake; preserving an original ordinary duck is
  a distinct guard worth validating.
- #44 (both enabled): +40/20 to −4/15. D08-R alone reproduces the loss;
  D15 alone is identical to baseline. Friend leads ♣J, the external ♣K
  is live (and follows in this deal), and using Mighty at T2 leaves a
  later settlement loss. The full trace is preserved.
- #25 (fixed preparation, no forced opening, D15 alone): +32/18 to −4/15.
  On friend ♦A at T2, baseline sheds ♠9 and the initial D15 sheds ♣3.
  Neither overtakes. This is the same separate discard risk as #52.

Each pair uses original hand ♠AK9 ♦– ♥AQ4 ♣A94 plus Joker; kitty
♦9 ♣3 ♠J; burial ♠J ♦9 ♥Q; 16NT, first-trick friend.
The 5-seat hand, action order, all trick contents, and winning seat are
available by locating the `DEAL` and respective `fresh` row in
`d15-return-data/fresh-combo.tsv`. A higher conditional mean does not
justify activating D08-R, nor the initial overly broad D15 by default.
