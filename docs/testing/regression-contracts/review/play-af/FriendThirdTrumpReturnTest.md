# mighty.ai.play.FriendThirdTrumpReturnTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
| returnsThirdTrumpFromGame62RecordedObservation() | 유지 | 62판 다리Q에 주공 T와 야당 3이 따라 기루를 연결할 여지가 있다. 세 번째도 다리8을 돌린다. |
| doesNotReturnWhenAllExternalTrumpsHaveBeenPlayed() | 유지 | 다리8 이외 기루가 하나도 남지 않아 기루 제거 목적으로 낭비하지 않는다. |
| doesNotReturnWhenDeclarerHasShownOutOfTrumps() | 유지 | 주공이 다리Q에 삽3을 버려 기루 부재가 확인되면 다리8 반환을 중단한다. |
| doesNotReturnWhenDeclarerHasRequestedASideSuit() | 유지 | 조커프를 끌3으로 호출한 공개 요청과 마지막 다리8 보존 근거가 있어 기루 자동 반복을 막는다. |
| cashesASideTopThatFinishesTheContract() | 유지 | 13다리에서 이미 12점이면 트A로 1점을 더 노리는 선택을 본다. 적 간 가능성이 남아 성공 확정은 아니다. |
