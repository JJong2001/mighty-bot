# mighty.ai.bidding.FullNoTrumpHandoffTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
+| seedEightPublishesOnlyLegalPreparationChangesAndSettlesWithoutForcing() | 유지 | 시드8의 위장 후 준비 전환은 기존 이력에 합법 변경만 추가하고 무강제 완주 후 명목 합계가 0이어야 한다. |
| repeatedSuitIsPrimaryAndLastFullSuitIsFallback() | 유지 | 덜다리→풀다리 강조 시 다리5 반환, 없으면 트5다. 강조 없는 풀다리→풀트는 마지막 문양을 쓰는 현재 해석으로 한정한다. |
| friendCashesIndependentTopBeforeReturningTheRequestedSuit() | 유지 | 마이티로 초구 승리 뒤 독립 트A를 소진한 다음 다리5로 반환해 승구와 선 연결을 구분한다. |
| singletonSideHandoffAndTopPromotionAreDifferentPlans() | 유지 | 삽Q는 K가 밖이라 트A로 승격을 시도한다. 삽K면 다리4로 마이티프를 만나 트 반환 요청이 가능하다. |
