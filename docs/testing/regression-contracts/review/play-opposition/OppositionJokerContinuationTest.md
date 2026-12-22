# mighty.ai.play.OppositionJokerContinuationTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| keepsJokerForLoadedTrickInsteadOfSavingAnExposedPointTrump() | 유지 | 다리3과 6만 나온 구에서 야당 단독 T를 아끼려 조커를 쓰면 더 큰 점수를 받을 수 없다. T 선택과 공통 배분 비교 진입을 함께 확인한다. |
| oneOutlierCannotOverrideTheUsualPlay() | 유지 | 소수 비교의 큰 단발 이익으로 조커 전략을 뒤집지 않는다. 표본 수와 조커를 아꼈을 때의 후속 승구에 따라 판단이 바뀌는지 본다. |
| repeatedContractStopsHavePriorityOverRawPoints() | 유지 | 두 배분에서 공약을 추가로 막으면 단순 득점 차이가 불리해도 우선한다. 최고 한 쌍을 빼고도 남는 실패 저지 효과를 가른다. |
| ordinaryTrumpAndJokerHavePairedSettlements() | 유지 | 트AQ와 J85에서 조커와 기루를 같은 배분으로 끝까지 재생한다. AQ의 Q 선택과 달리 주공 다리 소진이 보인 J85에서는 조커 후 다리K와 종구까지의 야당 득점 우위를 본다. |
| usesTheLastJokerAtTheFailureLine() | 유지 | 막자리 끌8로 1점을 보내도 되는 경계와 지금 조커로 실패시키는 경계를 한 점 차로 비교한다. 다음 다리Q 지원과 조커의 실제 두 점 이상 승구까지 검증한다. |
| reportsTheCostAndFrequencyOfPairedComparisons() | 유지 | 고정 엿트 16판의 800행동을 완주해 야당 조커 비교 횟수를 관찰한다. 실행 비용 관측용이므로 비교 수나 선택 우월성을 고정하지 않는다. |
