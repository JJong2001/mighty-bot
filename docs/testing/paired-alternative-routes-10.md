# Mighty milestone 10: preserve strategy without fixing the denomination

Seven more archive executions finalized, 14 pending. No engine source or
Full run. Trials use matched hidden deals with legal auction and play,
sampled preparation, and actual 40-chip settlement. For the rival 17C
case specifically, retain only rivals whose modeled hand supports 17C.

| ID | Left vs right | n | Better/tie/worse | Left minus right chips |
|---|---|---:|---:|---:|
| 11 | Open 15D vs 15S | 16 | 4/12/0 | +64 |
| 22 | 18NT vs 18H over credible 17C | 16 | 4/3/9 | −72 |
| 27 | Open 16NT vs 15S | 16 | 9/1/6 | +298 |
| 28 | Open 13S vs 15NT | 16 | 3/0/13 | −195 |
| 30 | Open 16NT vs 15D | 16 | 8/5/3 | +76 |
| 71 | HA support vs CJ support | 32 | 8/12/12 | −27 |
| 96 | CK friend retaining CQ vs HQ friend with heart entry | 24 | 4/5/15 | −232 |

Rows 11/27/28/30 remove unjustified opening-only exact outcomes while
retaining resource/evaluator and later-contest assertions. Row 22 tests
both credible same-height strains and does not change the separately
adjudicated #21. Row 71 preserves the top CK defense, allowing either
one-point contribution following the observed defense; the closest 16
deals favored HA, but the wider 32 reversed that finding. Row 96 checks
that the chosen named friend and retained promotion resources conform
to one of the two witnessed legal plans and the resulting opening is
legal. The live HQ combination required HA, HK, H9 and C3; neither that
route nor CK with CQ is required in every unrelated game.

Verification: all scope-specific first bid/weak-contest guards pass in
their selected run. The isolated #22 and #71 variants pass even though
unrelated original reds remain in the same parameterized test. The
promotion test passed. Rows #14 and #15 are still pending at their actual
later response decisions after the opening-only rule was separated.
The standalone #3 and scarce #23 samples are not closed here.