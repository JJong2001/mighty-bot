# mighty.ai.preparation.PromotionFriendComparisonTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| changesOnlyFriendAndRecognizesTheTwoPromotableHonors() | 유지 | 다리 KQ5는 외부 A 하나가 두 장을 올린다. 다른 준비를 고정하고 조커프와 초구프만 비교한다. |
| doesNotUseLengthAsAnAutomaticFriendRule() | 유지 | 기루 세 장과 다섯 장 모두 다리5로 승격을 노릴 수 있지만 트3의 기루 선출로는 대체할 수 없다. |
| doesNotCreditASecondOutsideBlockerOrAnAlreadyTopSide() | 유지 | 다리 QJ5는 AK 둘이 남고 AK5는 이미 탑이다. 둘 다 한 장 소진으로 두 장 새 승격 조건이 아니다. |
| requiresSettlementAndRouteGainsWithoutMoreSevereFailures() | 유지 | 정산과 진입 개선이 함께 있어도 심각한 손실 증가·불충분 표본이면 확정하지 않는 실험 기준이다. |
| leavesTheBaselineUnchangedByDefaultAndWhenTimeIsExhausted() | 유지 | 기본 설정과 남은 시간이 없는 경우에는 비교되지 않은 초구프가 기존 조커프를 대체하지 않는다. |
| proposesBothLowOpeningPlansEvenWhenExistingPlanLeadsTheKing() | 유지 | 기존 다리K 선출에서 5로 낮출 때 두 프렌드 안을 모두 생성하고 묻기를 고정한다. |
| confirmationUsesDifferentDealsAndComparesBothFriendsForTheSelectedOpening() | 유지 | 탐색 4배분과 확인 8배분의 독립성과 재현성을 확인해 결과를 보고 고른 배분만 재사용하지 않는다. |
| tracksEnemyJokerAndRequiresDeclarerToRecoverWithinTwoTricks() | 수정 | 조커가 2구를 가져간 뒤 3구의 끌7 승자 뒤에서 주공이 끌8을 내면 주공 승리다. 끌2로 바꿔 4구 다리K 회수 시점이 성립하게 했다. |
| defaultsToLowJokerLeadEvenWithoutTheTrialFlag() | 유지 | 실험을 끈 상태에도 다리K 선출 초구프를 다리5 조커프로 바꾸는 기존 정책을 별도 확인한다. |
| preservesAPlannedMightyButDoesNotTreatSideHonorsAsCertain() | 유지 | 마이티 선출은 확정 승리지만 다리K와 A는 상위 또는 초간 가능성이 있다. 확정 선취를 함부로 대체하지 않는다. |
| canLeadLowWithoutPromotionAndDoesNotOverrideAHandHoldingJoker() | 유지 | 다리 QJ5처럼 두 상위가 빠져야 해도 5로 조커프를 찾을 수 있다. 조커 보유 변형에서는 지정 자체가 달라진다. |
