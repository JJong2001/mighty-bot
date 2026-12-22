# mighty.ai.bidding.AuctionHybridWeightsTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
+| sixteenSuitedHybridDistinguishesCompetitiveSupportWithoutFilteringDisguise() | 유지 | 엿트 강패와 위장 약패의 가중치 차이를 확인하되 약패를 배제하지 않는다. 실험 정책의 경계다. |
| noTrumpAndFifteenSuitedKeepExactlyTheSoftWeights() | 유지 | 곱노와 닷트는 혼합분포 적용 대상 밖이라 기존 확률을 보존한다. |
