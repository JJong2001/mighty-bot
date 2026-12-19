# Second blind adjudication: return or take the lead

> Correction after reviewing the actual public setup and complete fixture: retain **B2-01 only** as an engine handoff. B2-02 is withdrawn. The 20-heart contract was forced by the test, not chosen by the engine. Declarer held only ♥Q/J/2, friend held ♥A/K/8/5, and Joker was outside. The deal is legally replayable, but this fixture does not establish a strategically credible 20-heart bidding/continuation path or that clubs is an engine error. The forced 20-heart arm was removed from the suite and handoff; its distinct no-trump counterpart still runs. The table below is historical evidence of what was first tested, not the current list of confirmed issues.

These are confirmed user strategy requirements for two specific legal replay positions, not universally applicable play rules. Engine source was not changed. Both cases stay red on this engine and are selectable via testKnownEngineIssues. Full and broad Regression still see them.

| ID | Position and expected action | Observed engine output |
|---|---|---|
| B2-01 | 17♠, defender 2 has no hearts. ♥3 is not safe with only the revealed declarer ally behind, so use ♠2 to take the lead rather than discarding. In the separately replayed branch where the ruff wins, lead diamonds for pressure. | Discards ♦6. When replayed from the user-approved ruff and actual win, leads clubs rather than diamonds. |
| B2-02 | 20♥, ♥A friend already won two heart tricks; one outside trump remains. In this fixture, preserve the remaining hearts and return spades rather than assuming a low trump or clubs is the correct continuation. | Leads clubs. The parallel no-trump continuation using ♥8 passes and is preserved. |

Replay uses the real round state and validates legal submissions, completed trick order and friend reveal. The pressure continuation does not assume the defender has access to the declarer's real hand. It starts from a legal branch conditioned on the ruff winning and does not assert a payoff for the continuation or a guarantee across unseen distributions.

Focused run: 3 executions, 1 pass and 2 policy-test failures; Q1 independently asserts two decisions in one execution. No Full rerun.
