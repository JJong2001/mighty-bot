# Contextual auction evidence in the personal strategy
Base: aa4d396. This change keeps the existing actual-chip settlement, preparation/play policy and risk checks. It does not lower the minimum paired evidence or change the 13–15 entry gates.

## What changes
- AuctionDealWeights / ContestedSuitAuction: distinguish a suited 16+ challenge from an opening and a same-suit challenge from a different-suit challenge. Inspect only legal ten-card allocations made from the remaining deck, using the offered contract's Mighty suit. A credible bid is favored, not treated as certain; the same bidder's earlier, correlated action is not multiplied again in the contextual lane. This is an engineering prior, not fitted human behavior.
- RuleBiddingPolicy: when our genuine suited bid is challenged, evaluate legal same-level NT reentry also on strong multi-suit normal control with Mighty but without Joker. That is candidate eligibility, not approval to raise. The auction replay can let the bidder remain an opponent, become a friend, or declare again; comparing final chip outcomes still determines the choice.
- DiscardPlanExplorer: for a non-20 NT contract against a public suited 16+, retain the usual plans and add at most two bounded, normal-play candidates for voiding the opponent's suit or keeping a low loss card there. Preserve independent tops/recovery; only the full preparation path evaluates these extra discard candidates. The cheap auction path and existing play policy are unchanged here. No separate role-score bonus or instruction using hidden cards was added.
- Override the new contextual bidding path for comparisons with -Dmighty.experimental.contextualAuction=false. Existing personal strategy switches were not changed.

## Reference hand and validation
Ten cards: SA SK S5 S3 D10 HA HK H3 H2 CK; five seats, 40 chips each. Exact bids below are observed tests, not assertions that force a result.

| Public situation | aa4d396 | Changed | Detail |
|---|---|---|---|
| Open | 15H | 15H | Unchanged |
| Opponent opens 15S/D/C/NT | Pass | Pass | Six-second budget; 0–2 completed pairs in the measured comparison, insufficient |
| Opponent opens 15H | 16S | Pass | Two completed pairs in changed run; not a validated EV superiority |
| Own 15H then opponent 16S | Pass | Pass | 12 base pairs, totals +86 pass / +82 16NT |
| Own 15H then opponent 16D | Pass | Pass | 12 base pairs, +5 / +80 |
| Own 15H then opponent 16H | Pass | Pass | 12 base pairs, −21 / +16 |
| Own 15H then opponent 16C | Pass | Pass | 12 base pairs, −43 / −10 |

The original early-likelihood lane accepted zero allocations on the four rebids. The new lane evaluates 12 completed pairs per case, about 0.60–1.28 s in this run. The point estimates above are base quick-comparison sums, not standalone proof of a safe raise; final decisions still pass the existing risk and paired-confidence checks. The reference expectations match 3/10 versus 2/10 previously. The four initial raises and three NT rebids remain unconfirmed; do not read this change as a proven stronger policy.

Independent model check, not a claim about human frequencies: of 15,000 random initial rival hands consistent with blockers, genuine-support incidence was 637 for 16S, 459 for 16H, 1662 for 16D, 1602 for 16C. Joker incidence in those sets was 43.6%, 59.7%, 44.7%, 47.7% versus 23.4% unconditioned. Under a separate genuine-policy replay, 16NT minus pass was +0.58 chip per board against both 16S (12 pairs, 95% interval −0.25 to +1.42) and 16H (12 pairs, −2.30 to +3.47). Every raise in those groups was met by a rival raise; this does not estimate playing 16NT ourselves. Against first rival 15H, 16S minus pass was +2.42 (12 pairs, −5.12 to +9.95). The sparse honest 15NT lane and the other unmatched branches need independent coverage before revising policy or time guards.

Regression tests: ContextualAuctionEvidenceTest, AuctionPosteriorDealsTest, ContestedSideAlternativesTest, PreparationExecutionParityTest, NoTrumpMidTossTest, NoTrumpMidTossFriendTest, NoTrumpFallbackReturnTest; also :bridge:decisionStatusCheck. These cover card/suit variants and conservative fallbacks at component level. They are not independent end-to-end EV evidence on a broad hand population. No full suite run.
