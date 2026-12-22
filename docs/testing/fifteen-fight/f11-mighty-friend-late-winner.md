# F11 — Mighty friend late winner management (experiment)

Option: mighty.experimental.mightyFriendLateWinnerManagement (default OFF).
This is a public-information-only no-trump named Mighty-friend policy. It does not change bidding, preparation, or friend selection.

- On a declarer-led, publicly secured continuing main run (at least two preceding same-suit declarer wins), while Mighty remains in the friend's own hand and at most six cards remain, rank the legal ordinary passing cards by public blocker count. Retain genuine ordinary masters ahead of speculative promotion. With no more than one point per opponent of remaining loss allowance, prioritize banking a blocked point into an assured partner trick over keeping it as an unproven winner.
- Near the end, if adding a point to a vulnerable declarer-led trick can make a tolerable loss decisive, select a legal ordinary nonpoint passing card instead, when available. Do not override a winning action or special call, a secured winner, compulsory follow, or an already lost contract. This is a conservative bound from current public points plus remaining opponent seats; it does not assert their hidden point holdings.
- Existing F08 and D15-R execute first. F11 is a restricted final safeguard; no change when the option is off. Main-run behavior is conditional, not an assumption that the declarer has a particular final card.
- Actual ordinary masters are based on visible higher ranks, not a claim that a still-live Joker is unavailable. Its legal influence is included in the current secured-winner check.

Focused coverage: MightyFriendLateWinnerManagementTest, legal full-deck diamond cash run, blocked HQ vs nonpoint, HA public master protection, option OFF and Mighty choice preservation. Entry-point assertions exercise both RulePlayPolicy.choose and chooseForContractTrial. Combined independent paired settlement study is tracked by the integration report.
Paired-study correction: seed 23220001 showed that after eight diamond cashes, the ninth-trick CK side invitation was missed by Mighty friend holding SA/C9, permitting a decisive four-point loss. F11 now recognizes a changed-suit declarer lead on the penultimate trick after at least three consecutive same-suit declarer cashes. When the current trick is not secured and no secured ordinary winner exists, use a legal winning Mighty before ordinary discard management. A publicly secured CA in the same fixture remains a pass; this is not a generic instruction to cover declarer. The exact legal replay and negative control are included in the focused suite.
## D20-R receiver extension (both switches required)

With F11 and mighty.experimental.noTrumpMainControlMightyCall ON, a side
point lead after at least two consecutive same-suit declarer cashes, with
an opponent visibly off-suit on the last cash, is a candidate public
invitation. A legal Mighty wins if the current trick is insecure and no
ordinary secured winner can be used. A secured ally winner is never
covered for this invitation. If a secured ordinary winning action is
available, use it without spending Mighty. After actual Mighty entry,
the friend may cash an independently secured ordinary winner before
the return. This uses the full isMasterLead safety condition; an unseen
Joker is not assumed to belong to the declarer. No hidden main length,
Joker custody or specific deal identity is consulted; this receiver cue
does not prove that the declarer's main is exhausted. Existing F11 is
unchanged when D20-R OFF; existing D20 is also unchanged.

The historical E4 deal (23260010, 17NT Mighty friend) already accepts
its third-trick DT invitation in the baseline. A legal exact replay
checks both live and contract-trial response and a secure side-ace
negative control with a publicly spent Joker. Explicit option isolation
is checked against a synthetic passing baseline.
D20-R additional safety: after the public Mighty entry and declarer Joker recovery, retain one legal nonpoint on a currently secured resumed main cash in last 2–3 cards when loss allowance ≤3. E5 23270006 corrected from -4/16 to +32/17. N1 23310000 was not used to force a hidden-information decision: CQ unplayed from friend perspective, so CT not proven secured.
