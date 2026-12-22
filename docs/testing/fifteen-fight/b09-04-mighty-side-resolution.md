# B09-04 — resolve side loss with Mighty while preserving Joker re-entry
Base engine 07a3257 (personal/strategy docs HEAD 05e8d49). See [initial diagnosis](b09-04-data/README.md). These are legal synthetic reconstructions, not the original unrecorded thirteen.

## Principle and implementation
- Side development and side-loss resolution are different. With an independently anchored ordinary main and own Joker, admit a nonmaster side lead to the allied Mighty even without outside-honor promotion or public bid in that side. A point-only nonmaster may also be an invitation.
- NoTrumpControlPlan evaluates natural sweep residual with ONLY the ordinary top run, using the same previously established residual boundary. Do not add Joker or the allied Mighty as main sweeps when assigned to recovery and side capture. Holding a Joker is still indispensable in this candidate. Unanchored weak main, no Joker and wrong ally do not qualify. Actual replay decides whether the friend wins, returns main, cashes a side winner, or whether Joker must retrieve.
- DiscardPlanExplorer emits the separate MIGHTY_SIDE_RESOLUTION route for legal midrange NT contracts; side relief is one trick, not assumed additional promotion. The full-contract path is unchanged.
- Normal planning prices existing alternatives first and compares one best structural side-resolution representative at every legal midrange level on eight common trials, then checks the selected candidate against the ordinary plan on 24 fresh pairs with conservative gain and no extra backrun/main collapse. A small screen can rank the first promising route but cannot approve it. The comparison is bounded by the existing separate two-second proof stages. On incomplete evidence retain the priced ordinary choice.
- Confirmed lightweight preparation compares those levels alongside the ordinary alternative using the existing common eight-pair conservative comparison and its shared time limit; fast fixed-award preparation can choose the new same-contract/same-burial route if the structural loss estimate is no worse. It cannot raise a contract just by this tie-break. No global bidding time change.
- Public play and bridge retain the exact selected friend/lead already supported by the common PreparationPlan path. No new strategy switch or rank/seed-specific rule.

## Results
Original diagnostic with fixed observed ten, 4 synthetic shapes x32 paired boards: 17NT side +36.06 chips, 113/128; 17NT main +16.28, 75/128; 19D same retained cards +11.44, 67/128. Case 1 actual policy completed 29/32 matched pairs: side 17NT +40.55, 29 makes; 17NT main +15.59, 17; 19D fixed +15.72, 19. Three incomplete pairs unscored.

Candidate-only prototype often chose 19NT. After the paired evaluation correction, case 1 selected 17NT side (autonomous new burial C3 H3 H4 and S2 opening in live; quick case H4 opening after alternate burial). Cases 2/3 can choose higher no-trump or fallback; 17 is not forced.

Fresh 64 matched deals, seed range 22134100..22134163, same case-1 thirteen, fixed old autonomous 19D C5 and new side plan at four heights (C3 H3 H4 buried, S2 opening):
| Arm | Quick chips | Makes | Actual chips (12 complete matches) | Makes |
| -- | --: | --: | --: | --: |
| old 19D | 15.6875 | 42/64 | 11.00 | 6/12 |
| new 16NT | 36.875 | 64/64 | 35.67 | 12/12 |
| new 17NT | 40.6875 | 64/64 | 36.33 | 11/12 |
| new 18NT | 34.0625 | 47/64 | 30.67 | 8/12 |
| new 19NT | 35.1875 | 46/64 | 32.00 | 8/12 |
Actual-policy extension stopped when another game ran long: 12 of intended 16 complete common matches; 4 incomplete, no imputation or outcome-dependent filtering. Same allocations as first 12 quick; the actual comparison is not an independent second population. Evidence supports considering lower NT heights here but not superiority for arbitrary hands.

## Verification
22/22 targeted tests including four new tests, D17/D19, weak main and side ace; policyParity and decisionStatusCheck passed. Final logging-only change: four targeted tests and bridge jar build passed. Direct normal bridge: cold first request stayed 15D (4691ms), second selected 17NT (4180ms), remembered Mighty friend and S2 opening. Fast exact 17NT chose the side resolution in 3/4 synthetic shapes; one retained the main opening. No entire regression, push, or launcher replacement. The unrecorded exact initial ten/kitty is not recoverable; before-kitty hypothetical expansion was stopped without conclusions.
