# mighty.ai.play.RoleStrategyUpdateTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| noTrumpJokerRemovesLastPrimaryBlocker() | 유지 | 끌A만 외부에 남아 조커로 빼면 KQ2가 이어진다. |
| oppositionJokerStripsDeclarersKnownLastTrump() | 유지 | 야당 셋이 무기루인 솔 후반에 남은 삽K를 조커로 뺄 수 있다. 묻혔을 가능성은 열어둔다. |
| oppositionFeedsBlockedShortQueenToAlliedAce() | 유지 | 마이티가 초구에 소모돼 동료 다리A에 막힌 Q를 실을 수 있다. |
| friendKeepsSideAceForDeclarersPublicOperatingSuit() | 유지 | 주공이 다리Q로 호출했던 문양의 A는 기루에 함부로 지원하지 않는다. |
| highNoTrumpUsesMightyOnReturnToSixCardAceTenPrimary() | 수정 | 메서드 이름과 달리 다리789가 전부 빠진 막자리 T 승리를 검증한다. 평가 경로까지 추가했다. |
| intermediatePointDeniesCheapFriendWinWithFourCardHolding() | 유지 | 다리 KJ54 야당은 낮은 3에 J로 압박하면서 K를 지킨다. |
| calledAceSignalsPrimaryBeforeAnyLeadInThatSuit() | 유지 | 닷노 다리A 지정을 주력 추정에 쓰는 야당은 다리 공격을 피한다. 프렌드의 실제 보유와 다르다. |
| highNoTrumpAceFriendAloneDoesNotDeclarePrimary() | 유지 | 곱노는 지정 A만으로 주력 문양을 확정하지 않는다. |
| repeatedPublicLeadsOverrideInitialAceFriendInference() | 유지 | 닷노에서도 트AK를 반복하면 지정 다리보다 실제 사용을 우선한다. |
| requestRuffedInSameTrickDoesNotAuthorizeReturningIt() | 유지 | 다리 요청 구에 간이 관측되면 그 선출은 이후 간 위험을 승인한 신호가 아니다. |
| declarerCanRenewRequestAfterObservingRuff() | 유지 | 간을 이미 본 뒤 주공이 다시 다리를 요청하면 반환 근거가 갱신된다. |
| ownJokerRemovesLastSuperiorTrumpBeforeLosingProbe() | 유지 | 삽K만 제거하면 Q가 살므로 낮은 삽으로 선을 잃기 전 조커를 쓴다. |
| highNoTrumpClubAceFriendStillDiscardsJokerOnOpening() | 유지 | 곱노 끌A프의 조커 초구 소모는 총에 딸릴 가능성을 전제한 기존 전략이다. 끌 장수가 다른 경우로 확대하지 않는다. |
| oppositionKeepsOpeningJokerWithStrongClubs() | 유지 | 같은 끌A 지정이어도 조커를 든 야당은 무효 초구에 소모하지 않는다. |
