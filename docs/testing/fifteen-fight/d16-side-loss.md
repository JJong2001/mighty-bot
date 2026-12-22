# D16: affordable no-trump side losses

Option `mighty.experimental.declarerNoTrumpSideLoss`: default OFF. No
change to bidding or prepared plans. The opt-in candidate compares an
existing special-control choice with a zero-point ordinary action.
No opponent hand is visible to the policy. Refuse full no-trump,
unrevealed friend, native late toss, imminent Joker expiration, the
absence of either remaining special, or an exhausted point budget.

On lead, the candidate needs an already established public side history
(the declarer earlier won the suit with an ordinary point card) and
a second low holding in that suit. It will not override an ordinary
winner or a planned opening. Public opposing 16+ evidence is a tiebreak
only; it does not admit a concession or imply ownership. Following a
buried void, opt in only when the opponent currently leads a scoreless
trick, we have zero ordinary cards in that suit, can shed an established
non-winner, and still have one point of slack after upper bounding the
possible remaining points this trick. Do not implement repeated loss
from the same previously unsuccessful lead as a standing policy.

The bound is the smaller of (i) the number of remaining seats that can
legally play any point card given public location/follow constraints and
(ii) the count of distinct possible point cards available to those
seats. It intentionally includes allied point cards if the opponent
might win. It is an upper bound for the single trick, not a guarantee
that the ensuing round succeeds; both special controls still need
lawful future timing. No recursive simulated play is used.

## Archived N5 causal controls

Fixed 16NT, discard ♦K/♦J/♠J, ♣A friend. Actual opening choice and force
arms are separately reported:

| Arm | Full points/chips | Cheap points/chips |
|---|---:|---:|
| Archived cheap opener ♣2 (replayed in both policies) | 14/−8 | 14/−8 |
| Fixed ♥A then ♣2, no other intervention | 9/−28 | 9/−28 |
| Fixed ♥A then ♣2, force ♥4 only at T6 | 9/−28 | 9/−28 |
| Also force the two previously verified friend yields | 16/+24 | 14/−8 |

The full controlled arm yields ♣3 under ♣Q and ♣6 under ♣J; ♣K takes the
subsequent ♣10. The cheap version spends Joker instead of ♣K on ♣10, so
the same forced ♥4 then has a different continuation. The archived −8
and user +24 are both reproduced, but they do not isolate D16: they
have different preparation/play prefixes. Never turn these forced arms
into production conditions. Research harness: `D16SideLossReplay.java`.

## Integrated D15-R and D08-R2; toggle D16 only

On the exact N5 deck, full chooses ♣3 and ♣6 autonomously, then ♣K;
D16 OFF chooses Mighty on T6 (14 points, −8), D16 ON chooses ♥4
(16 points, +24). Cheap gets the same two autonomous yields but spends
Joker on T5, so it does not reach the same T6 resource state. It remains
14 points/−8 with D16 either way. This is a **verified policy-path
difference**, not evidence that ♥4 itself failed in lightweight play.

Independent 16: same original hand and kitty; shuffle unseen, retain
only a hand where the legacy public-bid model considers rival 16♥
genuine; deduplicate ordered full initial holdings before replay.
Use seed 174295810. These are independent allocations, not independent
initial hands. Exact and independently drawn groups are separate.

| Engine | D16 OFF chip sum (makes) | D16 ON chip sum (makes) | Per-board delta | Changed |
|---|---:|---:|---:|---:|
| Full | +48 (5/16) | +108 (6/16) | +3.75 | 8/16 |
| Cheap | +52 (5/16) | +100 (6/16) | +3.00 | 4/16 |

No backruns. This is a small development cohort, not an untouched
post-design holdout. The first prototype lost 44 chips on #13 by giving
up the lead before immediate Joker development. Its ordinary ♣6/♣3
had one outside rank above the higher and two above the second; Joker
clubs removed the relevant blocker and the held pair then won. A
general guard protects an existing Joker lead with this viable
two-card development prospect. #13 is unchanged thereafter. Remaining
worst losses are −4 (#3 and #6 full, #6 cheap); #1 gained +36 in both.
Keep D16 OFF pending natural-hand evidence and resolution of T5
lightweight control use. Full raw action traces for initial and final
same-deck runs are in `d16-data/`.

Reproduce by compiling the research harness against engine classes and
running `mighty.ai.bidding.D16SideLossReplay docs/testing/fifteen-fight/ln-internal-fixtures.tsv 16`
with `mighty.experimental.declarerFriendWinnerYieldRefined=true` and
`mighty.experimental.declarerMightyJokerRotation=true`. The harness
toggles the D16 option on the declarer only.

## N5 lightweight parity follow-up

At N5 T5 the lightweight policy's original Joker choice comes from
`CardResources.protectiveJoker` and its `protectsPoints` route: it
plans to retain the independent ordinary top for later. Full play
also applies `RulePlayPolicy.preserveSpecialControls`, which chooses
the same-trick secure ♣K cover. Neither policy misidentified ♣K's
rank. The older optional lightweight correction for a long second
suit is inapplicable: N5 has only ♥6/♥4 plus ♠4 as its other ordinary
cards. D16 now narrowly permits an ordinary secure cover on an
already continuous public friend run when it removes the sole
ordinary follower, other directions still have loose cards, and both
special controls remain. It does not override a pass, unsafe cover,
forced Joker, penultimate/last-trick expiry, or late toss.

Exact N5 with D15-R and D08-R2 enabled: D16 OFF is 14 points/−8
in both paths; ON is 16 points/+24 in both. The enabled lightweight
line is now ♣K at T5, ♥4 at T6, Mighty at T7, ♠4 at T8, Joker at
T9. Nothing in the enabled arm is forced.

Same 16 conditional new deals, final full +48→+108 chips and final
lightweight +52→+100; 5→6 successes, 8 changed boards each, no
backruns. Relative to the *previous* D16 implementation, the new
cover rule changes four lightweight boards, with same aggregate:
#3 +28, #12 +4, #10 unchanged chips, #16 −32. This is not a fresh
holdout for the tuned policy and gives no basis for making D16 default.

### Fresh #16 adverse case

Friend returns ♣9 on T5 after two secure yields, rather than N5's ♣10.
Secure ♣K exists on both deals; publicly the #16 earlier seat and
zero-point current lead differ, but neither fact proves whether to
spend Joker or the ordinary winner now. Base lightweight spends
Joker, then retains ♣K as an independent T6 lead and makes 17 (+28).
New lightweight covers with ♣K and leads ♥4 on T6, then consumes
Mighty and takes the later Joker trick at T8; it makes 15 (−4).
Joker did not expire or become unusable. On the same hidden
allocation, an isolated forced T5 ♣K with D16 OFF makes 14 (−8);
an isolated forced T5 Joker with D16 ON goes back to 17 (+28).
Therefore the earlier cover selection is causal, with subsequent D16
play salvaging 4 chips rather than causing the loss. It is not proof
that Joker is always right on a low return. No additional fitted
threshold is introduced. Raw data includes both isolated-arm traces.
