# mighty.ai.preparation.PreparationFeedbackTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| preservesEstablishedTopsOverBlockedOrMerelyConnectedSide(String, String, String)[1] | 유지 | 삽J 대신 다리A를 버리면 K가 승격돼도 두 탑이 하나로 줄어든다. 마이티와 조커 보유 차이는 없다. |
| preservesEstablishedTopsOverBlockedOrMerelyConnectedSide(String, String, String)[2] | 유지 | 트J와 끌A를 바꾼 경우에도 끌 AK 두 승구를 지키는 원리가 같다. |
| preservesEstablishedTopsOverBlockedOrMerelyConnectedSide(String, String, String)[3] | 유지 | 다리K를 묻으면 A만 남아 삽J의 막힌 장수로는 잃은 승구를 채우지 못한다. |
| creditsDevelopmentWhenJokerAndSeparateRecoveryCanPromoteTheSide() | 유지 | 조커와 다리AK 회수가 있어 끌KQ는 A를 뺀 뒤 두 장의 승격 가능성이 있다. |
| buriesIsolatedSidePointWithoutSpendingRecoveryAce() | 유지 | 엿다리와 곱노를 모두 열되 다리 일곱 장을 깨지 않고 끌T를 묻어 끌A를 회수로 남긴다. |
| doesNotCutProtectedSideJackToAvoidSingletonWater() | 유지 | 닷트에서 다리 KJ와 기루를 지키고 끌T를 묻는다. 끌2를 남기는 쪽을 선호하되 삽 물패도 허용한다. |
| retainsLongSideInsteadOfScatteredWater(String)[1] | 유지 | 다리2를 더하면 다리 AJ632와 끌 네 장을 살리고 삽J·트38 정리로 마이티와 총을 남긴다. |
| retainsLongSideInsteadOfScatteredWater(String)[2] | 유지 | 다리4는 낮은 기루 보강이다. 트를 비워 간 기회를 얻는 묻기를 유지한다. |
| retainsLongSideInsteadOfScatteredWater(String)[3] | 유지 | 다리5로 356이 연결돼도 불필요한 삽J와 트38 대신 긴 끌을 지킨다. |
| retainsLongSideInsteadOfScatteredWater(String)[4] | 유지 | 다리7은 J 아래 별도 후속 기루다. 끌3을 포함한 끌 네 장 유지가 목적이다. |
| retainsLongSideInsteadOfScatteredWater(String)[5] | 유지 | 다리8 보강에서도 삽J를 묻고 마이티만 삽에 두는 원리가 같다. |
| retainsLongSideInsteadOfScatteredWater(String)[6] | 유지 | 다리9는 T 바로 아래여도 기루를 버리지 않고 고립된 삽J와 트 물패를 정리한다. |
| preservesLongSideAndSingletonGun() | 유지 | 트 네 장과 삽 KQ가 있는 패는 긴 부기루와 총을 살려야 한다. 실제 버림 세 장은 여러 안이 가능하다. |
| rejectsBrokenNoTrumpRoutes(String)[1] | 유지 | 삽A와 물패만으로는 다리·끌 회수나 조커 통제 후 승구가 부족하다. |
| rejectsBrokenNoTrumpRoutes(String)[2] | 유지 | 삽 KQT86543은 J 공백과 마쪼총 부재로 강제 소모 이후 주력 유지가 불안하다. |
| rejectsBrokenNoTrumpRoutes(String)[3] | 유지 | 삽 KJ76은 다른 문양 AK가 다 있어도 Q가 비어 마이티를 강제로 뽑기 어렵다. |
| rejectsBrokenNoTrumpRoutes(String)[4] | 유지 | 다리 KQJ9842는 총이 있어도 A가 추가로 남아 조커 소진과 다리 개발을 동시에 보장하지 못한다. |
| longJokerRoute() | 유지 | 다리 QJ98763과 끌A·조커는 마이티프 도움을 받아 곱노까지 평가하는 기존 상한이다. |
| missingPrimaryAceChangesContract() | 유지 | 다리2가 A면 상위가 완성된다. 곱다리 상한과 보강 후 풀노 비교 가능성을 구분한다. |
| eightSpadesAreNotAutomaticallyNoTrump() | 유지 | 삽 여덟 장은 노기루 탈락과 별개로 엿삽 시작과 풀삽 경쟁 상한을 갖는다. 선풀 강제는 아니다. |
| gunChangesJokerTiming() | 유지 | 끌A와 총이 있으면 마이티프를 쓰고 빵을 쏠 수 있어 삽 여덟 장의 풀노 후보가 열린다. |
| strongHandStillNeedsTrump() | 유지 | 삽 KJ76의 Q 공백은 기루 공약에서 사이드 AK 회수로 보완 가능하다. 개시와 최대치를 구분한다. |
| keepsProtectedSideKing() | 유지 | 트가 낮은 여섯 장인 극단 패에서 끌A와 다리K 받침을 지키는 단독 묻기 동작을 본다. 총까지 묻는 선택은 지정 전제 없이 일반화하지 않는다. |
| keepsDiamondRecoveryTopsOverBlockedClubHonors() | 수정 | 트 QJT에 다리 AK 회수를 남기고 끌 KQ 점수를 정리한다. 끌4와 6 중 어느 것을 남겨도 A 아래의 물패 한 장이라 허용한다. |
| discardAndContractAgree() | 수정 | 다리A가 없는 곱다리에서 트24 끌8을 묻고 총과 마이티프를 보존한다. 총이 있어도 외부 다리A를 동시에 없애지 못한다. |
| keepsTheDiamondRunAndRecoveryWhenComparingContractsAfterKitty() | 유지 | 다리 QJ98763과 끌A·조커는 기루와 노기루 양쪽 후보의 자원이다. 공약이 바뀌어도 이들을 버리지 않는다. |
| respectsRevisionCost() | 유지 | 물패를 묻고 이미 곱다리가 된 시점에는 공약 변경 비용을 다시 내지 않는 선택을 확인한다. |
| preservesKingBelowOwnedMighty() | 유지 | 곱삽에서는 다리A가 마이티이고 다리K가 일반 탑이다. 물패만 묻어 K와 조커프를 지킨다. |
| finalFullNoTrumpRequiresControlOfBothSpecials() | 수정 | 다리 AKQJ984는 끌A→빵과 마이티프가 가능하다. 빵 승리·반환까지 확정은 아니므로 현재 최종 풀노 미선택만 유지하고 후보 금지로 일반화하지 않는다. |
| primaryGapIsNotDiamondSpecific(String)[1] | 유지 | 다리 KQJ9842에서 A 유무로 노기루 자격과 풀 상한이 갈린다. 이미 본 기본 사례를 트 대조군으로 보존한다. |
| primaryGapIsNotDiamondSpecific(String)[2] | 유지 | 트 KQJ9842에서도 A 보강 효과가 같아야 문양별 예외를 피할 수 있다. |
| fullNoTrumpSignalsPrimarySuit() | 유지 | 직접 풀노를 낙찰해도 삽 KQT8654의 반환 희망을 풀삽으로 알리고 이미 선언한 이력은 반복하지 않는다. |
| solidSpadesUseJokerFriendForWater() | 유지 | 삽 AKQJ63과 다리A에서 세 물패를 조커프와 바닥으로 해결하는 곱노 입찰 평가다. 최종 성공 보장은 아니다. |
| flexibleSpecialsCanCompleteAceQueen() | 유지 | 마쪼가 직접 있을 때 트 AQ3에 트K프를 붙여 한 문양을 완성한다. |
| flexibleOpeningReevaluatesRealKitty() | 유지 | 닷노 후 삽234를 받으면 삽 A6532로 길어져 곱삽·다리A프 전환을 검사한다. |
| completeFiveCardRunWithFriendIsFullNoTrump() | 유지 | 다리 AKJ74와 각 문양 회수·조커를 갖춘 선풀 사례다. 조커 제거와 다른 회수 두 장 제거를 분리한다. |
| dominantNineCardsAreNotBlockedByMissingKingTemplate() | 유지 | 삽 AQJT98765와 조커는 K만 없는 깊은 주력이다. K 보유 형태만 허용하면 빠진다. |
| upgradedFullNoTrumpSignalsClubsForFirstTrickFriend() | 유지 | 끌 AJ982가 길어 풀끌을 거쳐 풀노로 반환 희망을 알리는 선언만 확인한다. 실제 프렌드 선택은 이 검사 밖이다. |
| keepsHeartAceQueenJackWhenBuryingForClubs() | 유지 | 엿끌에서 트 AQJ를 살려 K 소진 후 후속 승구를 만들고 삽7 다리2 트8을 정리한다. |
| comparesJokerFriendForLongDiamondsAndSoloForSelfControlledHand() | 유지 | 사용자 확인에 따라 다리 AKJT983과 삽 A86은 곱노 조커프로 추가 회수를 확보한다. 풀노에서 다리 AKJ9873에 트A와 마쪼를 직접 가진 대조군은 프렌드 없이 운영한다. |
