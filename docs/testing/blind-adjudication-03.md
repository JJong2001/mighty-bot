# Third blind adjudication: affected original executions

Only four original rows are adjudicated here. No claim is made about other hands in their clusters. No engine changes or Full run.

| Row | User line | Verified against current engine |
|---|---|---|
| 2 | Open 20NT from the original ten without depending on the kitty; no friend. | First-bid test fails: engine opens 15NT. Later no-friend decision did not run in this test. |
| 8 | Pass with the four-heart hand facing 15♥. | Dedicated test fails: increases to 16♣. Comparison of the same hand at other heights remains independent. |
| 62 | Ruff with ♠3, leave Joker in hand. | Original Joker expectation replaced. Legal replay chooses ♠3 and passes. |
| 92 | Announce 20♦ then 20NT, Joker friend; retain Mighty and all seven diamonds, run diamonds, use retained club to hand to Joker, reclaim return with Mighty. | Contract, public signal, friend and retained resources pass. Real play view leads ♣A, not a diamond. This narrower opening divergence is kept red; the subsequent club/Joker/Mighty interactions were not observed from the live policy. Multiple burials can pass. |

Use `gradlew.bat test --tests '*DiscardPlanExplorerTest.sampledComparesFullBySettlementRatherThanStructuralRank'` for the replay-sensitive preparation/play boundary (#92 is the second arm). The two opening-bid reproductions are now also in `testKnownEngineIssues`. No Full rerun and no claim of a new suite-wide count.
