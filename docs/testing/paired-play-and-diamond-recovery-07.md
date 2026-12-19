# Mighty public play and diamond recovery audit, batch 07

Base 2ea6b55. Archive IDs are original CSV lines. Pairs reuse the same visible
auction/tricks, actor hand, kitty, hidden deal and normal policy after forcing
the move. Hidden allocations were independently reshuffled; deals that did not
legally replay the fixed prefix or match the observed role were rejected.
Chip totals are acting-player receipts net of payments at 40 chips per seat.
A better mean is not necessarily a greater win frequency.

| ID | Comparison | Pairs | Left better/tie/worse | Left minus right | Verdict |
|---|---|---:|---:|---:|---|
| 37 | CA vs S7 in repaired, credible Joker-friend 16S | 32 | 11/8/13 | −84 | Require preserving SJ, not exact CA. The previous fixture buried Mighty and declared no friend. |
| 49 | C6 vs D6 once all thirteen trumps have actually been played | 32 | 11/11/10 | −12 | Retire the blanket diamond ban in the one-starting-trump synthetic; retain the legal contrast here. |
| 53 | C10 vs C8 under declarer club void | 32 | 6/23/3 | +5 | Both can be used without sacrificing high clubs; keep contrasting older arm. |
| 56 | SA vs CA on the named DK friend's club return | 32 | 24/5/3 | +924 | Preserve CA for club development in this shape; keep current failure. |
| 61 | DA feed vs D4 | 32 | 9/9/14 | +8 | Protect spade defense; no exact ace requirement. |
| 68 | H2 before Joker vs JK lead calling hearts in the 16NT sister case | 32 | 12/3/17 | +192 | Still pending; larger total gains versus fewer favorable boards. Distinct from the previously rejected 15NT case. |
| 69 | DJ point support vs S2 immediate low ruff | 32 | 8/16/8 | −19 | Both legitimate; do not require a point when a trump challenges for the trick. |
| 73 | H5 vs HQ under unrevealed alliance | 32 | 10/14/8 | −13 | Still pending; no compulsory low or high follow. |
| 107 | Legal 17D Joker-friend route vs live 15NT | 24 | 18/0/6 | +286 | Candidate omission; both achieved the contract on only 3/24. The advantage is chip damage control, not greater bid success. |

### Confirmed handoffs

**NT-MIGHTY-RETURN-DEVELOP (#56)**
From engine: gradlew.bat testRegression --tests "*splitNoTrumpSupportUsesMightyInOtherSuit" --offline.
16NT, declarer seat 0, named DK friend seat 1. Opening D3/DK/D4/D5/D6.
Friend returns C2/C3/C6/C7 before declarer closes. Remaining holding
SA C4 C5 C8 CA DQ DA HJ JK; S2 S3 H2 buried. SA wins the club return
without taking a club out of own length and preserves CA for the next
club rotation. Actual CA. First verified choice is
MightyReturnDevelopment.choose (line 45), no revision. The guard is
specific to a main suit with development left, another secure suit start
and no more valuable use of Mighty elsewhere. Do not apply if retaining
Mighty is essential insurance or the returned suit is already established.

**PREP-FIFTEEN-NT-DIAMOND-RECOVERY (#107)**
From engine: gradlew.bat testRegression --tests "*offersLegalDiamondRecoveryWhenTheAwardedNoTrumpHasNoRoute" --offline.
Award 15NT, first ten SA SJ S8 S3 DJ D5 D4 D2 H10 C4, kitty D3 H2 C2.
Feasible plan: 17D, bury C2 H10 H2, specify Joker friend, lead SA; keep
all five diamonds. Transition is legal after kitty (15NT→17D).
Actual live explorer generates no diamond plan; live choice stays 15NT
with Joker friend and S3 opening. The first verified missing route is at
the output of DiscardPlanExplorer.explore, not later expected-score
ranking. The counterfactual was played normally after preparation, not
claimed to be a generated candidate. Test requires candidate presence,
not automatic conversion. Do not generalize to short unsupported diamonds
or no secure opening.

### Earlier arithmetic correction

The earlier #83–85 diagnostic passed false as the declared-solo settlement flag
even though the public friend selection was NONE. This batch explicitly sets
the flag. Rerun yields identical decision directions and win/tie/loss counts;
the actual solo chip differences are +544, +688 and +1080 respectively, not the
unmultiplied +272/+344/+540. Other prior play pairs used a friend; no change there.

Verification: five initial targeted regular tests completed (three pass,
two expected red). The revised #69 test independently passed. Legal paired
diagnostics for the nine listed play/preparation decisions finished. No engine
source change, full suite, push or merge. Of 42 initially in review, seven
have dispositions in this batch; 35 pending.