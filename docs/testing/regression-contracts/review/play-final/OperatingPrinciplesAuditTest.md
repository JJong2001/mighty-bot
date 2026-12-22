# mighty.ai.play.OperatingPrinciplesAuditTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| queenSurvivesTheFriendsFirstAceReturnWithoutOwningJoker() | 유지 | 끌2로 호출한 뒤 트A에 Q가 아닌 4를 따라 K가 빠질 때 Q를 쓸 수 있게 한다. |
| queenSurvivesWhenAThirdTrumpWasAlreadyPlayed() | 유지 | 트2로 마이티를 찾은 이력으로 바뀌어도 반환 시 Q4가 남아 있다. 최초 장수만으로 Q를 던지지 않는다. |
| conversionReturnsTheCallSuitOnlyAfterTheAnnouncedTopsWereCashed() | 유지 | 엿트에서 곱노로 변경 후 트A만 소진됐을 때는 트T, AK가 소진되면 실제로 호출한 다리T를 돌린다. |
| knownVoidAttackPursuesMorePointsOnlyAfterTheContractIsAlreadySet() | 유지 | 주공이 트와 다리 모두 무문양이다. 엿노가 아직 가능하면 트9를 택하고 풀노가 깨졌으면 다리T로 추가 득점을 시도한다. 풀노 솔 실패 후의 극단 조건이다. |
| aGoodNextSeatDoesNotGiveUpTheTrickPoint() | 유지 | 직후 좌석 전망이 좋아도 현재 다리K로 확보할 점수를 포기하지 않는다. 좌석 평가와 즉시 득점을 대조한다. |
| trumpMustBeFollowedEvenIfDeclarerOvertookWithMighty() | 유지 | 트A를 마이티로 덮어도 트 추종 의무는 남는다. 다리J 지원이 불법임을 검사한다. |
| openingAceIndicatesMightyFriendWithoutRevealingTheSeat() | 수정 | 끌A로 이긴 프렌드가 두 관측에서 서로 다른 좌석이었다. 같은 자리와 손패로 다음 다리A 선출을 연결하고 주공이 후보로만 추론하는지 확인한다. |
| keepsAnUnplayedCallWhenTheDeclarersPublicVoidIsAvailable() | 유지 | 미사용 총을 보유한 변형에서도 이미 드러난 주공 트 무문양을 트9로 공격할 수 있다. |
| aSafeMainCanPrepareAnExtraFriendWinnerButABlockedMainKeepsItsSideEntry() | 유지 | 다리 AKQJ의 J를 9로 바꿔 끌A 선처리 후보의 성립과 사이드 회수 보존을 나눈다. 후보와 실전 선택의 범위를 구분한다. |
