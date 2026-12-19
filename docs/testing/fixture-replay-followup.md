# Fixture and assertion follow-up

Checkpoint: 6b17110, containing the raw 1,890-execution Full results. This follow-up changes tests only. It is not a new Full run or an updated Full failure count.

| Guard | Correction | Focused result |
|---|---|---|
| HighNoTrumpTest.actualRoundCarriesFullAnnouncementsIntoFriendPlay | Submit explicit, legal 20♠ → 20♥ → 20NT actions to RoundState and check exact carry-through into play. Planner preferences are still covered by plansFromActualKitty. | Pass |
| PreparationFeedbackTest.finalFullNoTrumpRequiresControlOfBothSpecials | Reject 20NT for the vulnerable fixture, not every suited increase; no claim that 20♦ is proven profitable. | Pass |
| PreparationFeedbackTest.preservesLongSideAndSingletonGun | Keep the Joker-call card, both spade honors, and at least four spades; do not lock an arbitrary off-suit burial order. | Pass |
| JokerCallDiscardTest (three related tests) | Separate Joker owned, Joker called, and outside Joker with Mighty called. Build a paired Joker-friend/ordinary-friend counterexample for the same buried call card. Do not pin unrelated discards. | 4/4, including pre-existing changed-contract guard |
| OperatingPlanTest.feedsOppositionTopTrumpAfterDeclarerLowersLead | Replace a diamond-void contradiction with a full deck and legal replay; verify both defenders supply points with a rear winner still available. | Pass |
| RoleFeedbackTest.feedsWhenDeclarerHasAlreadyShed | Use an actually played ♦5 to reveal the friend, and replay the declarer's now-legal heart void through RoundState. Keep the disputed point-support expectation. | Still assertion failure on legal input; discuss blind Q1 |
| SupportFlowTest.returnsHighestWaterAfterDesignatedAceRun | Add an initial side trick, then replay the lead change and full ♥A/♥K sequence. Keep HEART and NO_TRUMP separate. | NT pass, HEART still assertion failure on legal input; discuss blind Q2 |

Seven former failing executions passed in focused runs. Two disputed decisions still fail after legalization; that is evidence of a real policy disagreement, not yet a confirmed engine error. The row/status ledger for 1,890 executions remains unchanged because no Full was repeated. Remaining legacy inputs and strategy comparisons are still open. No production code, launchers, or Git remotes changed.
