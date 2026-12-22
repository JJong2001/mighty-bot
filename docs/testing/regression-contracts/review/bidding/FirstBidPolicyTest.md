# mighty.ai.bidding.FirstBidPolicyTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
+| overlapDoesNotVetoIndependentRoutesOrOtherSuits() | 유지 | 끌 KQJ72로 엿끌과 겹칠 때 조커·끌A 장문양·트A의 독립 보강과 삽 상대를 구분한다. |
| openAtFifteenButKeepTheBridgeWhenContested() | 유지 | 다리 KQJ4 조커와 트 여섯 장은 닷문양 개시와 경쟁 중 닷노 경유 엿문양을 구분한다. |
| legalStageAndActualTrumpAreEvaluatedIndependently() | 유지 | 트 AK23을 가진 패의 닷트 자격과 경쟁에서 실제 합법인 엿트가 다르다. |
| twoPlayableSuitsAreGenuineAndWeakSuitCanOnlyRestoreThroughLegalExit() | 유지 | 트와 다리 AK23은 모두 실문양이며 단독 끌A 위장은 엿노 복원 조건에서만 인정한다. |
| uncertaintyAndSmallEstablishedLossAreDifferent() | 유지 | 짝 부족·편차·일관된 3칩 손실과 안정적 1칩 이내 차이를 구분하는 구현 경계다. |
| currentPreparationAndPlaySeparateSuitRetentionFromNaturalNoTrump() | 유지 | 같은 3배분에서 실제 기루 유지와 마쪼·다중 A 엿노 복원이 가능한 위장의 적격성을 비교한다. 일반 수익 추정은 아니다. |
| oneDeterministicRollSetsTheCombinedDisguiseRate() | 유지 | 고정 난수 1만 회로 닷과 엿의 위장 비율 및 곱 비활성을 확인한다. 전략 최적 비율로 보지 않는다. |
| anUnfinishedComparisonCannotReplaceTheLegalDefaultWithADisguise() | 유지 | 마쪼와 다중 A가 있어도 0초 경쟁에서 미완료 위장을 선택하지 않는다. |
