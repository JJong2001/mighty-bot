# mighty.game.rule.RulesTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| mightyChangesOnlyForSpadeTrump() | 유지 | 삽 기루에서 다리A로만 교체해야 나머지 공약의 삽A가 보존된다. |
| gunChangesOnlyForClubTrump() | 유지 | 끌 기루에서 삽3, 그 외 끌3으로 콜 주체를 구분한다. |
| mightyBeatsEveryOtherCard() | 유지 | 마이티는 전 문양·기루와 조커 활성 조건을 바꿔도 최강이다. 합성 강약 비교다. |
| activeJokerBeatsEveryNonMightyOrdinaryCard() | 유지 | 2구 정상 조커가 모든 일반 기루와 탑을 이기되 마이티는 제외한다. |
| inactiveJokerIsWeakerThanEveryOrdinaryCard() | 유지 | 초구·10구·콜 응답의 조커는 비추종 물패보다도 약하다. |
| trumpBeatsLedSuitAce() | 유지 | 트2 간이 끌A를 이겨 랭크보다 기루가 우선한다. |
| ledSuitBeatsUnrelatedAce() | 유지 | 노기루에서 끌 선에 끌2가 다리A보다 앞선다. |
| rankOrdersCardsWithinLedSuit() | 유지 | 같은 트 문양에서는 K가 Q보다 높다. |
| jokerLeadSuppliesDeclaredSuit() | 유지 | 조커의 트 지정은 다리 기루에서도 트 추종을 만들며 콜이 아니다. |
| rejectsInvalidOpeningActions() | 유지 | 끌4 콜, 초구 끌3 콜, 따라내기 조커의 선 사용을 함께 막는다. |
| identifiesMightyWinnerBeforeFivePlays() | 유지 | 미완성 구에서도 삽A 선은 조커가 뒤따라와도 유지된다. |
| updatesCurrentWinnerDuringTrick() | 유지 | 트2 선이 트A 출현 후 교체돼야 중간 판단이 맞다. |
| emptyTrickHasNoCurrentWinner() | 유지 | 빈 구에서 가상 승자를 만들지 않는다. |
