# Mighty: 108 archived failures, final triage

All 108 original failed execution rows have a disposition. There is no pending
row or outstanding player question. This is a test-only change set with
targeted verification, not a report that the entire current suite is green.
The original 1,782 passing executions were not put through this audit.
No engine source, packaged launcher, remote push, or merge was performed.

| Final disposition | Archived rows |
|---|---:|
| A: Engine-side finding retained as a red check | 30 |
| B: Wrong test expectation corrected | 25 |
| C: Unsupported/obsolete test removed | 4 |
| D: Duplicate replaced by equivalent coverage | 1 |
| E: Strategic test reformulated to protect the viable choices or invariant | 48 |
| F: Pending | 0 |
| **Total** | **108** |

Of the 30 A rows, 29 are actionable reproduced rows, including the original
11, and one (#98) is separately tracked as budget-sensitive. A row is not a
root cause: mirrored holdings and nearby kitty variants can share an engine
cause. Start the implementation handoff at [engine-handoff-index.md](engine-handoff-index.md),
then follow the original and supplemental reproduction links. The
[final ledger](final-failure-disposition.csv) preserves the original CSV line,
class, method, display label, proof and actual disposition. Use the linked
documents/working tree for renamed current test identifiers.

## Final seven rulings

- #15: Under a fixed 15NT public start and rival 17H, 24 paired legal
  deals favor 17NT in 9 and 18D in 15, with total 17NT minus 18D of −24;
  17NT succeeds in 14 versus 10 for 18D. Preserve both choices and the
  NT resource check on removing SK. Keep canonical prior responses in the
  fixture instead of feeding an actual 18D into a scripted opponent turn
  that may be illegal. The separate legal rival 18H requires no particular
  response: even enriched sampling found zero qualifying rival hands in
  12,000 attempts, so that scenario provides no evidence to force 18NT.
- #23: For 18C, random filtering found only 1 qualifying hand in 8,000.
  A deliberately club-enriched 7–9-card sample found 24 qualifying deals
  in 57 attempts. Pass vs 18NT was 8 better / 0 tied / 16 worse, −229
  total. Permit both bounded responses; do not generalize this sample to
  real rival bid frequencies.
- #55: H9 vs D2 on new 64 paired deals, 23/11/30, −44: −62 if the
  unnamed actual ally held H7 and +18 if an opponent held it. Those
  owners were used in post-stratification, not made visible to the bot.
  Protect the distinction between inferred and confirmed ally and let
  the cheap trump or diamond probe compete.
- #68: Heart probe H2 vs declaring HEART with Joker, 27/3/34, +124
  over 64 new pairs. Compare both heart-development sequences; do not
  force one timing with an unknown Joker-call seat.
- #73: H5 vs HQ, 18/30/16, −19 over 64 new pairs. No robust mandatory
  rank is supported; protect that the queen is not marked secured with
  a possible Mighty behind.
- #77: Former required 15NT map for three cashes then SQ call was
  9/6/5 and +52 in the first 20 pairs, then 9/6/17 and −156 in 32 fresh
  pairs. Keep useful high controls across supported preparations and
  separately verify what the deliberate cash-then-call route does.
- #106: With 15NT already awarded, 15NT stay vs legal 16C before kitty
  was 10/0/6, +54 over the matched 16. Retain both and keep phase legality,
  without transferring a first-opening strategy to the award decision.

Last verification: all five selected play resource/timing invocations pass.
Six selected spread/before-kitty checks pass. #23 passed in its selected
parameterized run. #15 passed alongside the expected still-red #14.
Wider play diagnostic used 64 exact-public-information pairs per case;
the ordinary Regression group excludes that exploratory long-run diagnostic.
No Full rerun; this document makes no current global runtime or pass-total claim.

## Running and integrating

Start from [execution-and-integration.md](execution-and-integration.md).
Use the tests-only patch against the exact base when possible. For a branch
that already integrated earlier test changes, review changed paths and
apply only missing commits/hunks rather than applying the full patch on top.
Keep the original 11 and supplemental red reproductions for the engine owner.
Use the existing XML comparator when the owner later runs an equivalent suite:
a known red is visible, and a newly broken or newly skipped test is not
silently counted as a pass. Neither an automatic merge nor a production
fix is part of this package.