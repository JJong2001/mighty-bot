# mighty.ai.preparation.PreparationExecutionParityTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| rejectsTheUnapprovedFullRouteWhenTheOldDiscardIsAlreadyFixed() | 유지 | 끌7K를 이미 묻었으면 끌A프 승격 경로가 없어져 과거 풀노 인상을 재사용하지 않는다. |
| keepsTheEvaluatedSideEntryAndPromotesItsKingBeforeTheMainReturn() | 수정 | 트367을 묻어 끌7K를 남겼을 때 풀삽→풀노와 끌A프, 끌7 선출을 연결한다. 버림 순서가 달라도 같은 전략이다. |
| replayUsesTheLiveContractHistoryFriendAndFirstCard(String, int, Trump)[1] | 유지 | 닷노 낙찰에서 풀노 변경 신호와 프렌드·초구가 모의 재생과 같아야 한다. |
| replayUsesTheLiveContractHistoryFriendAndFirstCard(String, int, Trump)[2] | 유지 | 처음부터 풀노인 같은 패는 추가 이력 없이 재생과 동일한 지정 및 초구를 가져야 한다. |
| replayUsesTheLiveContractHistoryFriendAndFirstCard(String, int, Trump)[3] | 유지 | 엿삽 낙찰 변형은 마이티가 달라져도 실제 공약 이력을 재생이 따라야 한다. |
| replayUsesTheLiveContractHistoryFriendAndFirstCard(String, int, Trump)[4] | 유지 | 엿다리의 낮은 기루와 마이티 변형도 묻기·지정·초구가 같은지 비교한다. |
| auctionSamplerExecutesTheSameLowJokerOpeningRuleAsLivePreparation() | 유지 | 엿트 조커프에서 다리KQ를 유지하고 2부터 찾는 수를 빠른 평가에도 적용한다. |
| eligibleSampledAndNestedPreparationShareTheSameFallback() | 유지 | 잔고 40 조건의 중첩 준비와 빠른 표본은 같은 대체 경로를 사용해야 한다. 비용 최적화가 결정을 바꾸는지 본다. |
| auctionSamplerReplacesAnExposedSideAceWithoutChangingBidOrDiscard() | 유지 | 다리 AQ65가 남을 때 조커프를 다리5로 요청한다. A 노출을 피하도록 초구만 바뀌며 기존 공약과 묻기는 같다. |
