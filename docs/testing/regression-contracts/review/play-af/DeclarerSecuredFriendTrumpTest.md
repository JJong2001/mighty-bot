# mighty.ai.play.DeclarerSecuredFriendTrumpTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
| declarerKeepsTrumpAceWhenTheFriendsSideAceHasAlreadyWon() | 유지 | 막자리 끌A 승리가 확정이라 기루A를 남긴다. 다리7은 현재의 물패 선택을 기록한다. |
| keepsTrumpAsAnOptionWhenAnOpponentBehindCanRuff() | 유지 | 뒤 한 자리 간 가능성이 남으면 기루A로 덮는 행동을 비교에서 빼지 않는다. |
| allowsTrumpWhenEveryLegalPlaySpendsTrump() | 유지 | 남은 트 여덟 장 전부 기루이면 기루 보존이 합법 후보를 없애면 안 된다. |
| savesDoomedTrumpPointOnlyAfterComparingBothLastTricks() | 유지 | 9구에 트J가 마지막 구 외부 K에 질 예정이므로 지금 아군 끌A 위에서 점수를 확보하는 후처리까지 확인한다. |
| keepsTrumpAceWhenOvertakingCanLosePointsOnTheLastTrick() | 유지 | 같은 이력의 J와 A를 바꾸면 트A가 마지막 승구이므로 삽4를 버린다. |
| seventhTrickCashesJackBeforeThreeKnownHigherEnemyTrumps() | 유지 | 7구 외부 트 AKQ를 한 야당이 독점한다. J를 지금 쓰는 예외와 그 사유를 본다. |
| eighthTrickCashesJackBeforeTwoKnownHigherEnemyTrumps() | 유지 | 8구 외부 AK에 마지막 두 구를 내줄 수 있으므로 J를 아끼지 않는다. |
| eighthTrickKeepsAceWhenTheOpponentCannotSweep() | 유지 | 8구 트A 보유는 야당 독점을 막으므로 같은 J 처리 예외가 성립하지 않는다. |
