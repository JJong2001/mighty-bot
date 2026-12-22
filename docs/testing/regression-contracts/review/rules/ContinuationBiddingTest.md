# mighty.game.round.ContinuationBiddingTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| appliesFractionalFutureOnlyToBiddingAndUsesPublicAfterState() | 유지 | 프렌드 즉시 12에서 모의 미래 −7.25는 입찰에만 반영하고 준비에서는 제외한다. |
| neverQueriesTerminalStateAndKeepsPotPayout() | 유지 | 2칩 야당 파산 후에는 가상 다음 판을 호출하지 않고 팟 포함 실정산을 사용한다. |
| defaultsToImmediateAndKeepsExplicitContextBetweenCandidateDraws() | 유지 | 미래 평가가 없을 때 7, 가상 1.25를 주면 8.25이며 후보별 캐시가 분리돼야 한다. |
