# mighty.ai.play.TumbleRetainedAceReplayTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| comparesDefenderRepliesWithoutAssumingClubReturn(int)[1] | 유지 | 6구 삽4를 삽J가 잡은 뒤 야당의 7구 합법 응수를 모두 재생해 끌 반환을 가정하지 않고 완주한다. |
| comparesDefenderRepliesWithoutAssumingClubReturn(int)[2] | 유지 | 트컴 뒤 7구 삽4로 넘긴 경우도 8구 야당의 모든 응수에서 동일 이력과 합법 진행을 점검한다. |
| comparesLegalLeadsBeforeSpendingJoker(int)[1] | 유지 | 다리K까지 마친 6구 선출을 모두 바꿔 조커를 쓰기 전 대안을 비교한다. 정산 출력은 진단용이다. |
| comparesLegalLeadsBeforeSpendingJoker(int)[2] | 유지 | 트컴이 끝난 7구에 남은 선출을 각각 적용해 같은 패로 완주하는지 본다. 이 시점엔 조커가 없다. |
| comparesThreeLegalContinuationsAfterTheSamePublicPrefix() | 유지 | 8구에 삽4·마이티·끌K가 남아도 끌A가 보이지 않아 K를 탑으로 세지 않고 세 갈래를 모두 재생한다. |
