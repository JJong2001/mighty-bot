# mighty.ai.play.JokerResourceDecisionTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| queenWithTwoCoversCanBeEstablishedOnMightyBeforeGun() | 유지 | 트 Q23은 두 장을 지켜야 AK를 모두 견딜 수 있다. 총이 살아 있어 마이티에 조커를 내는 현재 방어 선택을 본다. |
| kingWithTwoCoversAlreadySurvivesAndDoesNotNeedJokerOnMighty() | 유지 | 트 K23은 2를 내도 A 한 번을 견디므로 조커를 낭비하지 않는다. |
| queenWithOneCoverIsNotEstablishedByDiscardingJokerOnMighty() | 유지 | 트 Q2는 조커를 내도 두 상위를 견디지 못해 조커 소진의 이점이 작다. |
| safeJokerCapturePathCanReplaceOneFutureRound() | 유지 | 끌3을 직접 들면 외부 빵이 없다. 트 Q23에서 조커로 향후 상위 한 번을 잡을 수 있어 당장 쓰지 않는다. |
| keepsRuffReserveAlongsidePointTrumpsEvenWhenTheTopAlreadySurvives() | 유지 | 끌 AJ98은 탑 자체뿐 아니라 점수 기루를 지키며 간할 여유도 있어 지금 조커를 쓰는 경우다. |
| preservesJokerWhenTheOnlyLowTrumpWouldJustCoverOneScoringTrump() | 유지 | 삽 K3에서 단일 점수 한 장을 위해 조커까지 쓰지 않는다. 최악 생존만으로 선택을 결정하지 않는 대조다. |
| pointsAreProtectedUsingCurrentRankRatherThanAceKingNames(String, boolean)[1] | 유지 | 트A 한 장은 마이티에 강제 추종하면 독립 승구가 사라져 조커로 대신한다. |
| pointsAreProtectedUsingCurrentRankRatherThanAceKingNames(String, boolean)[2] | 유지 | 트 AK 두 점수만 남았어도 각각 이길 수 있어 조커로 보존한다. |
| pointsAreProtectedUsingCurrentRankRatherThanAceKingNames(String, boolean)[3] | 유지 | 트K가 이미 빠진 AQ도 연속 승구라 같은 판단을 적용한다. |
| waterLetsBothJokerAndPointTopRemain() | 유지 | 트 A2의 2를 내면 A와 조커를 모두 보존한다. |
| afterMightyJokerCanCatchAnUpperAndKeepCoverForTheOther() | 수정 | 다리8 마이티 호출 뒤 트A·8·9에는 2로 따른다. 한 점에 조커를 쓰지 않고 다음 구 주공 K가 실제 나올 때 조커로 이겨 Q를 승격시킨다. 첫 구에서 조커를 쓰는 경우의 잔여 위협도 비교한다. |
| concentratedHigherCardsNeedSeparateRoundsButUncertainDistributionHasABetterCase() | 유지 | 나머지 세 자리가 무기루면 AK가 한 자리로 몰려 트Q 승격에 두 번이 필요하다. 미확정 분포에서는 한 번도 가능하다. |
| sameHandChangesJokerUseWhenOnlyPublicGunExposureChanges() | 유지 | 공개 끌3이 사라지면 빵 위험이 없어 트 Q23 보호보다 조커를 뒤에 쓰는 선택으로 바뀐다. |
| independentPointControlProtectionAlsoAppliesToGovernmentRoles(Role)[1] | 유지 | 주공도 트A가 유일한 기루인데 야당 마이티가 지배하면 조커로 A를 살릴 수 있다. 역할 대조용 합성 패다. |
| independentPointControlProtectionAlsoAppliesToGovernmentRoles(Role)[2] | 유지 | 다리5로 공개된 프렌드도 같은 트A 강제 추종에서 독립 승구 보존 원리를 적용한다. |
