# S06-R — bounded NT friend recovery alternatives

Default OFF, `mighty.experimental.noTrumpFriendRecoveryAlternatives`. No strategy defaults or production deadlines changed. The original `Hand.generate` excludes an own-top, gapped line when static `DiscardLine.developable()` fails and the leading rank has no blocker. In 98412978 it generated only a CONCEDE solo even though retained Mighty/Joker plus the independent spade cash and diamond entry can support a first-trick partnership. This is candidate omission, not settlement formula or a blanket solo penalty.

The added generator protects known ordinary cash, both specials and the entry suit (own top and two+ loose cards, no static promotion, another independent top), discards three remaining non-protected cards, and offers at most two executable same-contract plans when existing solo has estimated losses >=2. First-trick and external named top are distinct; neither guarantees the friend will win or return. No hidden opponent information, no specific card/seed conditions. New options are priced through matched settlement, existing baseline remains the unpriced fallback, and all existing options survive. Exact friend is retained. Cache snapshots include the experiment property. Full contract and established easy solo are excluded. Existing solo alternatives and other options are not changed.

## Matched replay

Original S06 128+128 common allocations, same 13-card hands, equal ledger. Separate archived deal. Fixed 8 internal samples before external replays; fixed sample changes only experimental clock handling, not live policy. Same public hand defines one preparation per arm, so 128 repeated deals are not independent first hands.

| Mode/cohort | n | OFF | ON | Difference (paired 95% CI) | makes OFF→ON | backruns | minimum | lower 5% mean |
|---|---:|---:|---:|---|---|---|---|---|
| quick archive |128|-99.875|21.9375|+121.8125 [113.262,130.363]|2→96|5→0|-240→-20|-212.57→-17.71|
| live archive |8|-124|25.5|+149.5 [119.796,179.204]|0→7|1→0|-240→-8|-240→-8|
| quick established solo |128|129|129|0|128→128|0→0|96→96|102.86→102.86|
| live established solo |8|122|122|0|7→7|0→0|-16→-16|-16→-16|

Exact seed quick -128→-20, live -128→+28. Both candidate lists 1→3. Baseline buries CQ,H5,S6 (quick) or CQ,H6,S6 (live), original H6/H5 opener; new legal plans bury CQ,H5,H6 and D3 lead, FIRST or DK named. Internal live eight paired totals -848, +184, +192; actual live selected DK; quick selected FIRST due to clear-gain rule. The selected plan is not forced to the user example, nor is all return assumed successful. The strong hand retains 9 candidates and exact fixed-mode selection (quick 16NT solo and live 17NT solo). This confirms absence of change for that strong case, not general population performance.

Timed first call archive: baseline chooseSampledConfirmed 2ms, ON 930ms selected FIRST; live 15ms→1161ms selected DK. Cold chooseSampled and chooseSampledKeeping ~2.04/2.09s ON fell back to legacy NONE rather than accepting incomplete paired sample. Therefore this incomplete budgeting problem remains material in B08 bidding. Representative strong timed live selected 18NT OFF and 17NT ON despite identical candidate inventory; time/JIT order confounds that run, not a causal strategy change. The fixed sample exact match is the appropriate isolation. Need independent initial hands and B08 comparison before adoption; recommend OFF pending that work.

Source S06RReplay.java uses S06Replay.java from ../s06-data; raw paired histories and all mode plans/times in replay-raw.zip. Reproduce: compile both source files against engine/build/classes/java/main; run mighty.ai.preparation.S06RReplay 128 quick with -Dmighty.verification.fixedDiscardSample=true, 8 live likewise, then 0 quick/fast/keeping/live without property for time-limited exact trace. No actual hidden cards enter selection; allocation supplied only for actual replay. No whole-suite regression, push or launcher build.
Selected regression: 15 tests, all passed; bridge policyParity and decisionStatusCheck PASS (see selected-tests.log).
