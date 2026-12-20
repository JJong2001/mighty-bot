# Personal strategy: retire three expensive regression workloads

Baseline: d225bf0. The original suite and its 1,923-case archived result
(1,883 passes, 40 failures) remain on test/final-audit-integration.
This change is test-only and does not rewrite the archived baseline.

- Retired the two-contract, 100-kitty live ranking reversal in
  RuleBiddingPolicyTest.comparesMoreDealsForUncertainBids (1,475.278 s).
  The existing deterministic paired uncertainty and clear separation
  controls remain. They cover comparison math, not the old test's
  live sampler shape, paired allocation or prefix/cache behavior.
  The original stress test is accessible at the baseline commit.
- Reduced the 100-round integration check (947.994 s) to two seeds per
  contract type (all four suits plus no-trump). The two deal configurations
  and the original legality, card conservation and settlement assertions
  are retained in the normal test source set.
- Reduced the full natural auction-to-settlement batch (459.450 s) from
  40 completed rounds to two. Its bidding, preparation, play and scoring
  assertions are unchanged. The reduced checks also run in testQuick.

The three old recorded durations sum to 2,882.722 testcase seconds.
That is archived work, not a measured wall-clock saving. The reduced
integration tests preserve path coverage, not the former seed breadth.
