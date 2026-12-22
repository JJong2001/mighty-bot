# mighty.ai.play.MightyDrawJokerPlayTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| spadePressureThenOffSuitSignal() | 유지 | 닷노 삽 KQJT에서 K로 시작하면 Q로 잇는다. 야당 마이티 뒤 트A에 다리8을 자유롭게 버려 다리 회수를 요청한다. |
| takesWithJokerAndReturnsTheVisibleRequest() | 유지 | 조커프가 공개된 다리8 요청에 조커로 승리하고 73 중 7을 반환한다. 실전과 평가가 같아야 한다. |
| forcedFollowIsNotASuitRequest() | 유지 | 다리2에 다리8을 따라 냈으면 자유 버림이 아니다. 전용 조커 개입을 차단한다. |
| doesNotSpendJokerWhenHoldingNoCardOfTheReturnSuit() | 유지 | 다리가 없는 조커프는 선을 먹어도 요청을 이행하지 못한다. 전용 개입을 보류한다. |
| jokerCallBlocksThisLineEvenIfAGivenHistoryShowsASignal() | 유지 | 이미 빵을 쏘고 있으면 다리8 신호가 있어도 조커로 선취할 수 없다. |
