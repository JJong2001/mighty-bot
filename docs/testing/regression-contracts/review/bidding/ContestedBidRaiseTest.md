# mighty.ai.bidding.ContestedBidRaiseTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
+| smallUncertainGainDoesNotRaiseSameStrain() | 유지 | 곱노 20 고정 대비 덜노 0·42의 작은 평균차만으로 같은 문양 인상을 강제하지 않는다. |
| consistentAdditionalRewardCanJustifyRaising() | 유지 | 네 쌍 모두 덜노가 8칩 더 벌면 곱노보다 높은 선택을 허용한다. |
| requiredLevelIsNotBlockedWhenNoLowerLevelIsLegal() | 유지 | 합법 저공약이 없을 때 0·42 덜노가 패스 0보다 우선한다. |
| differentStrainsStillUseTheExistingExpectedScoreComparison() | 유지 | 곱트와 덜노는 다른 운영이다. 동일 문양 인상 억제를 적용하지 않는 기존 비교 기준이다. |
