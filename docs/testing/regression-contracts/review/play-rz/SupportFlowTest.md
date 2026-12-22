# mighty.ai.play.SupportFlowTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| jokerFriendUsesOwnMightyBeforeFollowingWithReturnCard(int, String)[1] | 유지 | 엿노 삽K에 마쪼프가 삽2 대신 마이티로 먹으면 주력 반환이 가능하다. |
| jokerFriendUsesOwnMightyBeforeFollowingWithReturnCard(int, String)[2] | 유지 | 곱노 K 탐색에도 같은 두 특수 카드의 역할을 유지한다. |
| jokerFriendUsesOwnMightyBeforeFollowingWithReturnCard(int, String)[3] | 유지 | 풀노 삽Q에 마이티로 선을 잡고 삽2를 남기는 변형이다. |
| jokerFriendReturnsPreservedSpadeAfterMighty() | 유지 | 마이티 승리로 조커 보유를 알릴 때 아껴 둔 삽2로 직접 반환한다. |
| jokerRemainsAvailableForDeclarersLaterRequestInAnotherSuit() | 유지 | 삽2를 돌려 Q로 회수한 뒤 끌5가 나오면 새 문양 요청에 조커를 쓴다. |
| declarersPrimaryRunAfterMightyRemovalDoesNotCallJokerAgain() | 유지 | 같은 Q 회수 뒤 삽9는 주력 연속 승리로 읽고 조커를 빼지 않는다. 실제 남은 JT를 프렌드가 안다고 가정하지 않는다. |
| singletonMightyRouteDoesNotWasteJokerOnSpades() | 유지 | 딸마로 삽을 잡고 돌릴 삽이 없을 때 즉시 조커를 쓰거나 조커 삽컴을 하지 않는다. |
| jokerRecoveryReadsDeclarersFreeDiscardInsteadOfOldPrimary() | 수정 | 야당 마이티에 한 대 맞은 수순을 곱노로 고쳤다. 트에 버린 다리2를 읽어 34 중 4로 회수시킨다. |
| followingDeclaredSuitIsNotAFreeDiscardSignal() | 수정 | 같은 곱노에서 다리 선에 다리5를 따라낸 것은 요청이 아니므로 삽6을 준다. |
| recoveryRequestEndsWhenDeclarerRegainsLead() | 수정 | 곱노 다리4 반환에 A로 회수한 뒤에는 이전 다리2 요청이 만료된다. |
| earlierJokerDiscardIsNotReinterpretedAfterLaterMightyRemoval() | 수정 | 첫 끌A를 야당에 주는 수순을 곱노로 변경했다. 조커 승구의 과거 버림보다 나중의 삽Q 호출에 T를 준다. |
| firstTrickFriendReturnsSpadesAfterThreeSideWinners() | 유지 | 초구프가 삽K로 잡고 트·다리·끌A를 현금화한 뒤 최초 문양의 높은 삽8을 준다. |
| ordinaryWinnerOfLaterRequestReturnsThatSuitBeforeOpeningSuit() | 유지 | 트K 선 뒤 다리2 요청을 A로 받았다면 가장 최근 요청으로 다리8을 반환한다. |
| doesNotSpendMightyWhenRevealedFriendsDiamondAlreadyWins() | 유지 | 프렌드 다리8이 이미 이긴 막자리에서는 일반 다리로 따르거나 넘고 마이티를 아낀다. |
| continuesSameSuitAfterDesignatedAceRunInNoTrump() | 유지 | 트A프가 AK 후 85에서 8을 주는 53장 연결 사례다. 풀노 선택을 검증하지 않는다. |
| followsSideDescendingAfterAllOpponentsShowVoid() | 유지 | 야당 전원 삽 무문양이 드러나도 주공 K에 높은 8부터 정리한다. |
| followsSideDescendingWhileOpponentsMayStillFollow() | 유지 | 야당이 삽을 따라도 같은 84에서 8을 먼저 낸다. |
| pressesMightyFriendWithRemainingMinimumHigherCard(String, String)[1] | 유지 | 주공 트Q에 야당 K로 뒤 마이티를 압박한다. |
| pressesMightyFriendWithRemainingMinimumHigherCard(String, String)[2] | 유지 | 주공 트J에 Q로 한 단계 위에서 압박한다. |
| pressesMightyFriendWithRemainingMinimumHigherCard(String, String)[3] | 유지 | 트9에 T도 같은 승격 압박을 할 수 있다. |
| pressureAlsoAppliesAfterOpeningTrick() | 유지 | 끌A 이후에도 트Q를 K로 넘어 마이티프를 요구하는지 근거까지 본다. |
| supportsUnusableSidePointsWhenDeclarerHasAlreadyWon() | 수정 | 주공의 유일한 기루가 A였던 엿트 배분을 기루 일곱 장으로 변경했다. 막자리 프렌드는 홀로 남은 다리K를 지원한다. |
| joinsFirstTrickFriendWithLowestWinningRuff(int)[1] | 유지 | 초구 선 다음 자리에서 트2로 끌A를 간해 합류한다. 높은 기루는 보존한다. |
| joinsFirstTrickFriendWithLowestWinningRuff(int)[2] | 유지 | 한 명이 끌을 따른 뒤에도 트2가 현재 최저 승리 간이다. |
| joinsFirstTrickFriendWithLowestWinningRuff(int)[3] | 유지 | 두 명이 끌을 따른 뒤 트2로 승리를 시도하는 자리다. |
| joinsFirstTrickFriendWithLowestWinningRuff(int)[4] | 유지 | 막자리라 트2만으로 초구프가 확정된다. |
| showsRemainingTrumpOnDeclarersCountedTop(String, String, String, String)[1] | 유지 | 트AK가 마이티 구에서 빠지면 주공 Q에 J로 기루 길이를 알린다. |
| showsRemainingTrumpOnDeclarersCountedTop(String, String, String, String)[2] | 유지 | Q까지 빠진 변형은 J 아래 T 지원이 같은 역할이다. |
| showsRemainingTrumpOnDeclarersCountedTop(String, String, String, String)[3] | 유지 | QJ까지 빠져 T가 탑이면 비점수 9도 높은 순으로 보낸다. |
| firstTrickFriendUsesJokerBeforeUncertainTrumpReturn(String, String)[1] | 유지 | 초구프 트KQ는 A가 보이지 않아 조커로 트컴한다. |
| firstTrickFriendUsesJokerBeforeUncertainTrumpReturn(String, String)[2] | 유지 | 트AK가 손에 있으면 조커보다 A 반환이 먼저다. |
| declarerPreservesTrumpWhenFriendMightyWins(boolean)[1] | 유지 | 공식 마이티프가 선을 잡았을 때 주공이 물패를 버려 기루를 보존한다. |
| declarerPreservesTrumpWhenFriendMightyWins(boolean)[2] | 유지 | 현재 구의 마이티 공개만으로도 같은 판단을 한다. 지연된 상태 표시를 의도한 관측 반례다. |
| forcedTrumpDiscardRemainsLegalUnderFriendMighty() | 유지 | 남은 아홉 장이 전부 기루라면 마이티 승구에도 기루를 낼 수밖에 없다. |
| friendHidesFromOppositionMightyAttackUntilDeclarerActs(String, String)[1] | 유지 | 야당 삽K에 주공이 아직 안 냈고 삽34가 있어 3으로 숨는다. |
| friendHidesFromOppositionMightyAttackUntilDeclarerActs(String, String)[2] | 유지 | J만 남아 흘리면 점수를 줄 수 있으므로 마이티로 잡는다. |
| friendRespondsToDeclarersActualActionOnMightyAttack(String, String)[1] | 유지 | 주공이 삽4로 흘린 것을 본 뒤 막자리 마이티로 회수한다. |
| friendRespondsToDeclarersActualActionOnMightyAttack(String, String)[2] | 유지 | 주공 다리5 버림으로 선을 넘긴 경우도 마이티가 필요하다. |
| friendRespondsToDeclarersActualActionOnMightyAttack(String, String)[3] | 유지 | 주공 트5 간이 이미 이기면 삽4를 따르고 마이티를 보존한다. |
| declarerRequestedMightyIsNotHiddenAsOppositionAttack() | 유지 | 야당 선과 달리 주공이 직접 삽2로 찾았으면 즉시 마이티를 쓴다. |
| retainsUsableSideTopWithPaddingForLaterSupport() | 유지 | 다리A에 끌A를 버리지 않는다. 받침도 있고 향후 독립 승구가 된다. |
