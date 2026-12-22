# F11 — Mighty friend late winner management (experiment)

Option: mighty.experimental.mightyFriendLateWinnerManagement (default OFF).
This is a public-information-only no-trump named Mighty-friend policy. It does not change bidding, preparation, or friend selection.

- On a declarer-led, publicly secured continuing main run (at least two preceding same-suit declarer wins), while Mighty remains in the friend's own hand and at most six cards remain, rank the legal ordinary passing cards by public blocker count. Retain genuine ordinary masters ahead of speculative promotion. With no more than one point per opponent of remaining loss allowance, prioritize banking a blocked point into an assured partner trick over keeping it as an unproven winner.
- Near the end, if adding a point to a vulnerable declarer-led trick can make a tolerable loss decisive, select a legal ordinary nonpoint passing card instead, when available. Do not override a winning action or special call, a secured winner, compulsory follow, or an already lost contract. This is a conservative bound from current public points plus remaining opponent seats; it does not assert their hidden point holdings.
- Existing F08 and D15-R execute first. F11 is a restricted final safeguard; no change when the option is off. Main-run behavior is conditional, not an assumption that the declarer has a particular final card.
- Actual ordinary masters are based on visible higher ranks, not a claim that a still-live Joker is unavailable. Its legal influence is included in the current secured-winner check.

Focused coverage: MightyFriendLateWinnerManagementTest, legal full-deck diamond cash run, blocked HQ vs nonpoint, HA public master protection, option OFF and Mighty choice preservation. Entry-point assertions exercise both RulePlayPolicy.choose and chooseForContractTrial. Combined independent paired settlement study is tracked by the integration report.