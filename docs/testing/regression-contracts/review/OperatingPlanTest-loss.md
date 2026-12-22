# mighty.ai.play.OperatingPlanTest

lossPosition에서 초구부터 7구까지 야당이 얻은 것은 4구 조커 승리 0점과 7구 다리A·J 2점이다. 8구 막자리 주공은 끌KQ 2점을 보고 있다. 이 검사는 솔 선택의 적절성을 판정하지 않는다.

| 메서드 | 판정 | 근거 |
|---|---|---|
| shedsAtLastSeatWithinContractBudget() | 유지 | 엿삽에서 트2를 버려도 누적 4점이다. 외부 기루와 마쪼가 사라져 남은 삽AK가 이긴다. |
| ruffsWhenSameLossBreaksContract() | 수정 | 곱삽은 4점 실점 순간 실패한다. 물패 한 장을 금지하는 대신 현재 2점과 실제 승리 행동인지 검사한다. |
| includesOwnDiscardedPointInLoss() | 수정 | 엿삽이라도 트T를 더하면 누적 5점이다. 같은 2점 조건에서 간으로 잡는지 확인한다. |
| leavesSingleWaterUntilEnd() | 유지 | 이번에는 주공이 마이티로 선을 잡았다. 두 기루 승구를 먼저 돌리는 국소 수순이며 A 우선은 기존 순서로만 본다. |
| invitesOnlyJokerThreatAndKeepsLastPoint() | 유지 | 앞서 삽K에 전원이 다른 문양을 낸 상황이다. 남은 조커에 점수 기루를 거듭 노출하지 않는지와 마지막 구 보호 사유를 확인한다. |
| keepsPointTrumpForTenthWhenJokerDeclines() | 유지 | 남은 외부 8장은 조커와 점수 7장이다. 9구 삽5에 조커가 나와도 최대 3점, J면 4점이라 곱삽의 성패가 갈린다. |
| baitsOnceThenPreservesLastPoint() | 유지 | 삽6에는 점수 유도가 없었다. Q를 한 번 제시한 뒤에는 J를 아끼는 두 시점을 묶어 검사한다. 실제 기루 분포가 드문 경계 사례다. |
| capturesSmallTrickToPreserveDevelopmentPlan() | 수정 | 외부 기루와 마쪼가 소진됐다. 삽A와 K 어느 쪽도 간으로 이기고 끌6·Q를 남긴다. K만 지정하는 대신 승리와 부기루 전개 사유를 함께 확인한다. |
