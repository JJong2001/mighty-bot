# Phase 3 — friend selection and settlement economics

Baseline: 081fbbb. Research only; production code and defaults unchanged. D18-R, D20-R and F11 remain ON; legacy D20, B09-06 and B09-01-R remain OFF. Existing D19 ON, existing D04 OFF. No full regression, push, launcher replacement or phase 4.

## Decisions

| Study | Recommendation | Evidence |
|---|---|---|
| D04-R | Keep D04 OFF; investigate direct named-A candidate generation | E, new 128 quick paired deals: FIRST/C6 +17.63, CA/C6 +21.16, CA/HA-C6 +18.69. The existing D04 option produces only SIDE_ENTRY. No-clock internal comparison: FIRST +15.5 vs named SIDE +12.0 on eight common samples. E live paired 16: FIRST +34.25, direct +32.75, D04 +24.25. Independent 32 hands x4 quick: D04 -0.66 relative baseline; direct vs FIRST +1.47 with backruns 2->4. Do not force direct route; independent live support insufficient. |
| D19-R | Keep existing D19 and actual opening participation policy | Own chips, legal A vs low: representative +5.21 (125 pairs), independent -0.86 (123 pairs); representative four hands x32 and independent 32x4 overall. Live eight representative and eight independent +6.625 and +0.375, broad intervals. Tested own/public-information EV model did not generalize. Declarer benefit is not the participant's own benefit. |
| S06 | Retain actual ledger logic; new candidate-generation repair needed | 14,636 rows reconciled. Equal-ledger representative quick 128: 16NT solo +117.25, 20NT with friend +80 actual despite +112 nominal. Strong solo route valid. Archive 98412978 fresh128: existing AUTO solo -99.875, user FIRST D3 +21.3438 (delta +121.219 [112.71,129.73]); makes 2->94. Exact seed -128 vs -20; DQ first winner lacks a diamond to return. Only solo CONCEDE candidate generated in both modes. |

## Follow-up candidates (not implemented or authorized here)

1. Prioritize missing viable FIRST_TRICK/ordinary friend plans on weak but recoverable NT hands. Do not ban solo or alter actual chip settlement. Use retained/buried cards and public auction, ensure whole legal return/recovery path, price alternatives on shared independent distributions. Protect the strong 16NT solo example. The missing route in 98412978 is not a small scoring error; without a candidate no financial comparison can occur.
2. Evaluate direct main low call with named A as a distinct plan from side-A-then-call. Check live vs quick cost and actual friend return, as E quick advantage did not replicate in live subset. Do not activate existing D04 globally.
3. Keep opening participant incentives self-centered, public-information only. No automatic A participation; opponent/friend profitability is not interchangeable.
4. Missing balances deliberately fall back to nominal; some HonorGambleTrial play evaluation is also nominal. No evidence that RoundSettlement is incorrect. External server settlement is unverified. Don't change the rules without a separate audited task.

## Reports and provenance

- [D04-R](d04-r-named-ace-review.md), 9aa3269, d04r-data. 3 selected tests passed and both bridge checks.
- [D19-R](d19-r-participation-economics.md), 0eab070, d19r-data. 11 selected tests passed.
- [S06](s06-chip-collection.md), 8e2dd25, s06-data. 19 selected tests passed and both bridge checks.

These are controlled conditional cohorts, not natural auction frequency estimates. Repeated allocations within one hand are not independent initial hands; see each study's paired and hand-cluster intervals. Selected tests may overlap across studies. All raw and replay files in those commits.
