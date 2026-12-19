# Mighty milestone 11: actual prior auction and resolved opening

Seven more archive rows finalized. Seven remain. Same deals used on both arms;
public auction held fixed, normal play, 40 chips, no pot. The rival qualification
filter models ordinary strong calls, not empirical opponent behaviour.

| ID | Left vs right | Pairs | Better/tie/worse | Net chips |
|---|---|---:|---:|---:|
| 3 | open 15NT vs 15S after acquiring HA | 16 | 4/5/7 | −82 |
| 5 | 15NT vs pass against credible 15D | 16 | 2/10/4 | −30 |
| 5 | 16D vs pass on same credible rival deals (previous batch) | 16 | 6/1/9 | −53 |
| 14 | 16NT vs 17S after own 15NT, credible rival 16H | 16 | 12/0/4 | +258 |
| 20 | 16NT vs pass over credible 15C | 16 | 7/0/9 | +94 |
| 24 | 16H vs 15NT over credible 15C | 16 | 3/3/10 | −642 |
| 43 | 17NT with SQ friend vs live 19S with DA friend, opponent qualified for 16C | 32 | 32/0/0 | +3604 |

- #3 keeps the original unsupported-hand and suited ceiling checks; an extra
  recovery ace can make a low NT plan viable but does not require it.
- #5 now evaluates the actual observed third response; pass outperformed both
  bids here, but no unconditional bid requirement is manufactured.
- #20/24 preserve bounded competitive choices. Their exact parameter rows
  passed. The same parameterized method still has known separate reds.
- #101 actual bridge showed 15H → 17NT, no friend, C4/D4/S4 buried, C2 opening.
  A forced D4 opener in the old test is literally unavailable. The new
  conditional check preserves the DK entry if chosen and respects the
  resolved solo opener if not. Targeted test passed.

## Supplemental handoff NT-HEART-RIVAL-RESPONSE (#14)

Public auction: seat 0 15NT, seat 1 16H, seats 2/3/4 pass. Seat 0 hand
SA SK SJ S3 CA CK C7 HA H3 JK. Actual response 17S after the canonical
15NT; compare 16NT at the same level as the rival's suited call.
Both arms won 12/16 when declaring, but 16NT collected +258 more
across those boards. Keep the failing later-response assertion; do not
force the initial denomination. Earliest confirmed difference is
RuleBiddingPolicy.choose after 16H; shortlist/pricing not separated.
Reproduce: gradlew.bat testSlow --tests "*competesInNoTrumpWithTwoExtendableSuitsAndBothSpecials" --offline.
Diagnostic: gradlew.bat test --tests "*compareLaterHeartContestsAfterTheCanonicalNoTrumpOpening" --offline.

## Supplemental handoff PREP-LOW-KITTY-SQ (#43)

Use the exact round from batch 08: 17NT award, opponent 16C signal, own
SA SK S5 S3 D10 HA HK HQ H2 JK + D2 D3 D4. Bury D10 D2 D3,
nominate SQ and open S3. In the qualifying rival sample, the legal
counterfactual succeeded 29/32 vs 0/32 for the live 19S route. The live
explorer does offer a 17NT no-friend concession (buries S3); it omits this
specific fallback. Test candidate presence, not compulsory selection.
Reproduce: gradlew.bat test --tests "*HighNoTrumpTest.plansFromActualKitty" --offline.
Diagnostic: gradlew.bat test --tests "*widensTheRemainingLowKittyAndSpreadWitnesses" --offline.

Targeted bidding/play regression for #3/#5/#101 succeeded (12 cases).
The #43 candidate guard is intentionally red. No production source,
Full, push or merge. Previously confirmed errors and original eleven
handoff items are preserved.