# Mighty engine handoff index

Use the original 108-row [disposition ledger](final-failure-disposition.csv)
as the archive key. Its class/method/display are the original identifiers,
not necessarily the latest method name. Each entry below links to the
current test or reproducible fixture. Count engine-related archive rows,
not unique causes. Do not reinterpret a corrected expectation or a failed
exploratory diagnostic as an engine defect.

## Reproduced engine differences

| Rows | Problem or shared investigation | Current reproduction |
|---|---|---|
| 2, 8, 10, 48, 65, 70, 75, 79, 92, 108, 109 | Original 11; unchanged governance | [Original handoff and commands](final-engine-handoff.md) |
| 14 | 17S instead of the preferable bounded 16NT response after own 15NT and rival 16H; exact timed decision, not proof of shortlist omission | [Late auction](paired-late-auction-and-opening-11.md#supplemental-handoff-nt-heart-rival-response-14) |
| 19, 31 | 16NT challenge over 16C; buried low diamonds and named HK on 18NT | [Blind batch 04](blind-adjudication-04.md#supplemental-engine-handoff-five-confirmed-differences) |
| 25 | Exact alternate 16C hand should pass for friend prospect; model offers 16NT | [Reproduction and paired control](blind-audit-04-progress.md) |
| 34 | Last seat spends Mighty even though cheap C5/C8 secure the opening | [Secured ordinary ruff](paired-audit-05.md#supplemental-engine-handoff-friend-secured-ruff-34) |
| 41, 43, 44, 45, 46 | Several missing high NT plans with correct burial and named SQ/CA; possible shared candidate-generation family, not five proven root causes | [Kitty candidates 41/44–46](paired-high-no-trump-08.md), [qualified-rival 43](paired-late-auction-and-opening-11.md#supplemental-handoff-prep-low-kitty-sq-43) |
| 56 | On low club return, use Mighty to keep CA in the club-run plan | [Return-development branch](paired-play-and-diamond-recovery-07.md#confirmed-handoffs) |
| 64, 76 | Opposition banks H10 instead of H5; declarer preserves last trump and does not feed DQ | [Blind batch 04](blind-adjudication-04.md#supplemental-engine-handoff-five-confirmed-differences) |
| 86 | Standalone 15NT tumble discard/friend/opening works, but the combined plan is omitted | [Tumble bundle](paired-qualified-rival-09.md#supplemental-handoff-prep-tumble-cross-suit-call-86) |
| 97 | CA-named 17NT route with playable low-club entry disappears before scoring | [Blind batch 04](blind-adjudication-04.md#supplemental-engine-handoff-five-confirmed-differences) |
| 99, 100 | Two mirror rows, one proven absence of the full-length SK-friend burial | [Matched spade candidate and command](paired-auction-and-preparation-06.md) |
| 107 | Legal 17D recovery plan with five diamonds missing after 15NT award | [Diamond recovery](paired-play-and-diamond-recovery-07.md#confirmed-handoffs) |

For any link whose heading anchor changes during future work, open the linked
document and search the numbered archive row. Keep original and supplemental
coverage. Use targeted tests; intentionally red results are not to be
quarantined just to produce a green suite.

## Timing-sensitive separate investigation

Row 98 remains under the agreed 15D expectation with reproducible 15D and 17D
outcomes across timed runs. It is not one of the stable handoff rows. Before
changing a bid policy, isolate budget-dependent candidate enumeration and pass
outcomes rather than infer an exact defect from one run. See
[original handoff](final-engine-handoff.md) and [ledger](final-failure-disposition.csv).

Candidate-admission protections do not require mandatory final selection.
Compare alternatives on the same visible decision state and the same legal
hidden deals. The audit did not change engine source or run a new Full suite.