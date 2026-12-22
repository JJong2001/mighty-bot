# Phase 1 adoption and settlement audit (2026-12-23)

Approved defaults: D18-R, D20-R, F11 ON; legacy D20 OFF. D20-R retains the late-call fallback. No other defaults, bidding thresholds or time limits changed. This is a source configuration adoption only; launcher replacement is deferred until phase 4.

## Reconciliation of +56.325 chips

All replays used five 40-chip seats and zero pot, with **declarer seat 0** recorded by `ChipEvaluation.projection(result, f.solo(), ME).immediate()`. The friend chip column is separate; no team sum was reported as declarer chips. These are fixed legality-preserving play studies, not natural contract frequencies.

| Cohort | Contract | Declared solo | n | A old | B old D20+F11+D18-R | C D20-R+F11+D18-R | C range |
|---|---|---|---:|---:|---:|---:|---|
| Representative | 16NT | yes | 32 | 119.50 | 119.50 | 119.50 | 96 to 144 |
| Representative | 17NT Mighty friend | no | 128 | 31.96875 | 39.96875 | 40.53125 | -20 to 44 |
| Previous fresh | 15 clubs | yes | 16 | 44.50 | 44.50 | 44.50 | 40 to 56 |
| Previous fresh | 16NT | yes | 16 | 119.00 | 119.00 | 119.00 | 96 to 144 |
| Previous fresh | 17NT | yes | 16 | 129.00 | 129.00 | 129.00 | -16 to 160 |
| Previous fresh | 17NT Mighty friend | no | 64 | 22.9375 | 30.125 | 30.6875 | -60 to 44 |
| Previous fresh | 18NT Mighty friend | no | 16 | 33.00 | 33.00 | 33.00 | -36 to 48 |
| Independent new | 17NT Mighty friend | no | 96 | 31.375 | 30.45833 | 32.375 | -60 to 44 |

Representative C: 16NT solo sum 3,824; 17NT Mighty friend sum 5,188. (3,824 + 5,188)/160 = **56.325**. This is a correct mixed-contract overall mean but must not be interpreted as average 17NT Mighty-friend settlement. 17NT Mighty friend maximum = 44, mean = 40.53125 over 128. For 16NT solo the distribution was 96 x1, 112 x19, 128 x8, 144 x4.

Formula from RoundSettlement.nominal: base = teamPoints - contract + 2*(contract-13) when successful; otherwise the deficit (capped at -15 for backrun). Unit = base times NT multiplier 2 (otherwise 1), declared solo multiplier 2 (otherwise 1), and full-contract multiplier 2 (none here). Declarer receives 2 units with a friend, 4 without. Actual payments are limited by losing non-declarer balances, here 40 chips; no unpaid successful payment alters the friend-contract totals. For example 17NT/20 with a friend = (3+8)*2*2 = 44; 16NT solo/18 = (2+6)*2*2*4 = 128. No full contracts were included.

Recomputed each of 3,840 raw records (384 deals x five policies x two modes) from contract, solo flag, result points and public chip table: **3,840/3,840 declarer settlements matched**. `settlement-audit.csv` records per replay, `settlement-by-contract.csv` groups all arms and modes. Original results remain intact. The no-friend fixtures were originally included to check D18-R; do not use pooled means to compare 17NT friend performance.

## User-adopted configuration

Explicit JVM false still opts out, and the selected option is recorded in the strategy report. D20-R automatically includes the old D20 fallback without requiring D20's switch. D18 original late route stays enabled. EvaluationOptions distinguishes explicit overrides within each process; no launcher switches changed.
