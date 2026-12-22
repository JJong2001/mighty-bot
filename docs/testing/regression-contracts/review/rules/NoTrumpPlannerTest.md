# mighty.ai.planning.NoTrumpPlannerTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| eightHeartsAndOneSideRequestCanPlayFullNoTrump() | 유지 | 트 8장과 다리6에 마이티를 쥐면 조커프 지원이 필요한 계획이다. 이 검사는 실제 풀노 낙찰을 단언하지 않는다. |
| connectedTwoSuitHandReservesMightyForEnemyJoker() | 유지 | 곱노 삽 AKQJ·다리 KQJ8·끌 AK에서 다리A프가 상위를 연결해야 한다. 사용자가 솔을 제외하고 조커 한 대의 위험을 감수하는 지정을 확인했다. |
| allOrdinaryTopsNeedControlOverJokerTiming() | 수정 | 삽 KQJ로 마이티를 압박하고 사이드 세 AK로 회수할 수 있다. 사용자 확인에 따라 트3과 끌3 모두 노기루 가능으로 검사한다. 새 이름은 connectedSpadesAndSideAcesCanPlayNoTrumpEvenWithoutTheGun()이다. |
| delayedCallUsesOnlyOwnEightWins() | 유지 | 다리 AKQJ와 마이티·총 조합의 지연 가능성을 다리 상위가 빈 조커 보유 대조와 나눈다. |
| suitNamesAndLowNumbersDoNotDefineThePlan() | 유지 | 다리·트·끌의 같은 8장 구조가 모두 풀노 후보에 드는지 확인한다. 실제 선택은 별도다. |
| excludedFriendCardCannotBeRequested() | 유지 | 묻힌 다리A는 다른 자리에 없어 지정할 수 없다. |
| gunAndTwoConnectedSuitsAreNotRejectedBySingleLossGate() | 유지 | 삽 KQJ4와 끌 AK9843에서 마이티프와 총을 쓸 수 있다. 256표본과 85%는 현 분포 모형 재현 조건이며 실전 성공률 근거는 아니다. |
| evaluatesSixteenNoTrumpWithSplitSupport() | 유지 | 마쪼를 쥐고 다리 AQ3의 K를 연결하는 엿노 경로가 입찰과 지정에 남는다. 상한은 해당 후보의 기존 동작이다. |
| comparesOpeningFriendWhenLongPrimaryHasMissingKing() | 수정 | 트A와 QJ 사이의 K프 외 초구프 경로가 풀노에 남아야 한다. 보유 삽A라는 내부 표식 대신 실제 초구프 지정을 검증한다. |
| choosesSuitFriendBasedOnSideConnectionWithGun() | 유지 | 엿트 고정 시 다리 KQ2·QJT2·QJ2에 각 다리A프·초구프·조커프를 비교한다. 낮은 기루 네 장의 합성 준비로 입찰 추천과 구분한다. |
