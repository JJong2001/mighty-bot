# mighty.ai.play.RulePlayPolicyTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| acceptsExplicitSecondTrickNoTrumpMightyHandoffEvenWithHigherLowSpade() | 유지 | 엿끌→곱노 후 삽2에 삽4로는 뒤가 불확실해 마이티로 요청에 응한다. |
| savesMightyWhenOrdinaryCardSecuresExplicitHandoff() | 유지 | 막자리 삽6이면 보통 카드로 이겨 마이티를 남길 수 있다. |
| savesMightyWhenDeclarerHasAlreadySecuredTrick() | 유지 | 이미 주공 삽5가 이기는 막자리라 삽2를 따라 선을 지킨다. |
| declarerProtectsFriendTrumpAce() | 유지 | 끌A프 삽A가 막자리까지 앞서므로 주공은 마이티로 밟지 않는다. |
| friendProtectsDeclarerAceBeforeLastSeat() | 수정 | 초구와 이후 추종을 정합적으로 맞췄다. 프렌드가 트A에 2로 따를 때 외부 조커 가능성만으로 마이티를 쓰지 않는다. |
| answersLowTrumpRequestWithAce() | 유지 | 끌K프가 주공 삽2 요청에 기루A로 받는다. |
| distinguishesKingPlanFromActualEnemyAce() | 수정 | 초구 기루 이력을 트로 대체했다. 주공 K 탐색은 흘려도 실제 야당 A가 나오면 마이티로 잡는다. |
| oppositionAvoidsUnhelpfulTrumpLead() | 유지 | 야당의 초반 삽K 선은 주공 기루 제거를 도울 위험이 있어 타문양을 택한다. |
| friendReturnsHighTrump() | 유지 | 끌A프가 기루 AK2 중 A로 반환한다. 기루2 강제 대조가 잘못된 저반환을 감지한다. |
| returnsAnnouncedSuitWithoutCallingJoker() | 유지 | 14트→닷노의 공개 트를 K로 돌려주며 끌3 콜을 피한다. |
| takesOwnMastersBeforeReturn() | 유지 | 초구 마이티를 쓴 프렌드가 끌AK를 갖고 있어 끌A부터 쓴다. 삽 반환을 항상 먼저 하지 않는다. |
| signalsDescendingLowCards() | 유지 | 프렌드의 트46에서 6으로 높은 물패 신호를 준다. |
| usesJokerBeforeLastTrick() | 수정 | 8구 동안 문양별 두 번씩 모두 따르게 해 허구 무문양을 없앴다. 9구에 조커로 선을 내야 효력이 있다. |
| doesNotInferVoidFromSpecialCards() | 유지 | 트A에 마이티는 트 부재를 증명하지 않지만 다리3은 증명한다. |
| capturesActuallyPlayedJoker() | 수정 | 모두 트를 따르는 초구 뒤 실제 조커가 주공 트A를 덮으면 마이티프가 회수한다. |
| usesJokerOnNinthTrickWhileFollowing() | 수정 | 주공의 여덟 승구에 마이티가 포함된 것을 확인한다. 9구 트2에 조커로 승리하면 트A로 10구도 이긴다. A부터 쓰면 남은 조커가 마지막 구에 무효가 된다. |
| countsConsumedSpecialCardsAndTrumpAce() | 유지 | 마쪼와 기루A가 모두 나가 K는 탑이나 물패부터 처리할 경로도 있다. 탑 여부와 선출을 분리한다. |
| supportsUnsecuredOpeningInsteadOfThrowingDeadJoker() | 유지 | 초구 삽5에 마쪼만 합법인 프렌드는 무효 조커보다 마이티를 써야 한다. |
| supportsUnsecuredDeclarerWithOrdinaryWinner() | 유지 | 트5 호출에 트7은 앞자리 임시 승리라 프렌드가 마이티를 쓴다. |
| preservesMightyOnDeclarerTopWithSameHand() | 유지 | 같은 패에서 주공 트A이면 7로 따르는 대조다. |
| usesNinthJokerOnUnsecuredDeclarerLead() | 유지 | 9구 트2에 외부 상위가 가능해 프렌드가 마지막 유효 조커로 잡는다. |
| preservesKingPlanWithOnlyPointTrumps() | 수정 | 초구 기루 이력을 제거했다. 주공 K에 QJT뿐이면 T를 따르고 마이티를 아낀다. |
