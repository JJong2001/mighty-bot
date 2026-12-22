# mighty.ai.play.declarer.DeclarerStrategyTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
| opensFirstTrickFriendInTheSuitWithTopHonorsAndPromotion() | 유지 | 다리 AKT4에서 4로 초구프를 만나 QJ가 빠지면 K가 확실한 연속 탑이다. |
| callsMightyBeforeSpendingTheTopNeededForTheReturn() | 유지 | 다리 AJT962에서 A부터 쓰면 반환 뒤 진입이 약해져 2로 호출한다. |
| takesTheSideAceBeforeCallingForAHeartReturn() | 유지 | 끌A를 먼저 쓰고 트 AQ87에서 7 또는 8로 요청해 트A를 돌려받을 수 있도록 남긴다. |
| preservesTopCardsOnAnUnbeatableClubKingReturn() | 유지 | 끌A는 주공 손, 프렌드 K가 막자리까지 승리하므로 A를 아껴 후속 진입을 남긴다. |
| longSpadeRunCallsJokerInSpadesForSeventeenAndHeartsForTwenty() | 유지 | 끌K 선취 후 곱노는 삽6으로 조커를 요청하고 풀삽 신호가 있던 풀노는 트6으로 요청한다. 높이와 신호가 동시에 바뀐다. |
| extraSupportCandidateKeepsMainAndUsesSideTopsBeforeRequest() | 유지 | 엿다리 신호를 남긴 곱노에서 끌AK를 먼저 쓰고 트8을 내며 다리 AKQ를 회수용으로 남긴다. |
| extraSupportCallsMightyAndShedsTheRemainingSideLoserOnFriendsWinner() | 유지 | 마이티프 변형에서도 트8로 부르고 프렌드 끌Q 확보에 삽3 또는 4를 버린다. |
| extraSupportCandidateIsNotOfferedWhenOneConcessionIsEnoughOrMainHasNoEntry() | 유지 | 트A로 한 대만 맞으면 되거나 다리 T987이어서 주력 진입이 없으면 같은 추가 지원 계획을 만들지 않는다. |
| securesOpeningBeforeJokerCall() | 유지 | 엿끌 조커프에서 자체 초구가 마이티뿐이면 먼저 잡은 뒤 끌2로 조커를 부른다. 실제 총 호출과 구별한다. |
| usesNaturalOpening() | 수정 | 엿다리 조커프 초구 삽K로 마이티를 아낀다. 삽 반환을 원한다는 기존 제목은 후속 신호와 충돌해 삭제했다. |
| firstTrickFriendOverridesOwnOpening() | 유지 | 같은 패도 초구프이면 스스로 이기지 않고 끌2로 선을 넘긴다. |
| opensWithSideWaterOnFullNoTrump() | 유지 | 삽 KQJ762와 복수 사이드 A가 있어 풀노에서 끌2로 마이티를 부른다. |
| doesNotConfuseTrumpAceWithMighty() | 유지 | 동일 패 엿삽에서는 다리A가 마이티, 삽A가 기루라 마이티로 선취한다. |
| keepsItsBestTrumpWhenTheOnlyOutsideOrdinaryTrumpIsHigher() | 유지 | 삽KQ 뒤 외부 A가 남아 J가 탑이 아니다. 다른 문양이나 낮은 기루로 탐색하는 선택권을 보존한다. |
| doesNotStripOnlyAlliedTrumpsAfterOpponentsShowVoid() | 유지 | 삽2프만 기루가 남았음을 전원 공개 무기루로 확인하면 일반 기루도 삽컴도 중단한다. |
| doesNotAssumeOpponentsAreVoid() | 유지 | 야당 하나가 삽3을 따랐다면 전원 무기루를 확정하지 않고 조커로 삽을 제거한다. |
| distinguishesLowReturnFromSafeAce() | 유지 | 프렌드 삽6에 T가 앞선 경우와 삽A가 승리한 경우를 구분해 후자에서는 마이티로 덮지 않는다. |
| ruffsWithFragilePointTrump() | 유지 | 외부 A에 노출된 삽J를 다리K에 간해 점수 두 장을 확보하고 낮은 기루를 남긴다. |
| doesNotReuseSpentFriendMighty() | 유지 | 초구에 나온 마이티를 다시 부를 수 없다. Q로 선을 되찾은 뒤 K로 이어가며 사유에서도 호출을 제외한다. |
| disposesNinthJokerOnSecuredFriendWin() | 유지 | 9구에 프렌드 마이티가 이기고 마지막에 트A가 남으므로 무효가 될 조커를 처리한다. |
