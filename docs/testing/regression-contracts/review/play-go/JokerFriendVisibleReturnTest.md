# mighty.ai.play.JokerFriendVisibleReturnTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| returnsTheOpenedSuitAfterTheOrdinaryHonorsFallWithoutSpendingJoker() | 유지 | 엿노 삽6에서 KQ가 빠진 뒤 조커를 바로 쓰지 않고 삽9를 돌리는 보수적 기본 경로를 확인한다. 유일한 정답이라는 의미는 없다. |
| compulsoryClubFollowDoesNotTurnOurOwnJokerGuessIntoAClubRequest() | 유지 | 조커로 끌컴한 뒤 주공의 끌5는 의무 추종이다. 자유 버림 신호로 잘못 읽어 끌 반환을 강제하지 않는다. |
| supportedClubReturnUsesTheHighestClub() | 유지 | 엿끌→곱노 이력이 더해지면 끌 근거가 생겨 끌67Q에서 Q로 높은 반환을 한다. |
