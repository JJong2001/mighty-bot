# mighty.ai.bidding.ContractStagesTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
+| sixteenSpadesCanStartAtFifteenNoTrumpAndRestoreBeforeKitty() | 유지 | 상대 닷트 뒤 삽 KJ52와 다리A로 닷노 진입 후 바닥 전 엿삽 복원 경로가 있다. |
| postKittyConsidersSpadesButKeepsDiamondsOnActualSettlement() | 유지 | 바닥 다리7A로 닷다리 유지와 곱삽 전환을 모두 검토하고 40칩 조건에서 삽A프를 택한 현 동작을 보존한다. 로그 형식에 종속된다. |
| sampledPreparationNeverRanksAllDiscardCombinations() | 수정 | 기존 이름은 전수 계산 여부를 주장하나 실행량을 측정하지 않았다. sampledPreparationKeepsTheAwardAndDiscardsThreeDistinctCards로 고쳐 닷다리 및 서로 다른 세 장만 보장한다. |
