# mighty.ai.play.GeneralOrdinaryAttemptTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| attemptUsesRelativeRankAndAlreadyActedHolders(String, String)[1] | 유지 | 트8을 막자리에서 9로 이긴다. 상위 보유 가능자가 이미 모두 제출한 조건이므로 특수 카드에 기대지 않는다. |
| attemptUsesRelativeRankAndAlreadyActedHolders(String, String)[2] | 유지 | 트T에 트J는 점수지만 승리가 확정되어 우리 팀이 가져간다. 낮은 숫자만 허용하지 않는다. |
| attemptUsesRelativeRankAndAlreadyActedHolders(String, String)[3] | 유지 | 끌8에 끌9로 승리해 같은 판단이 트에 종속되지 않는다. |
| attemptUsesRelativeRankAndAlreadyActedHolders(String, String)[4] | 유지 | 다리T에 J로 이기는 삽 기루 변형이다. 다리A는 마이티지만 뒤 차례가 남지 않았다. |
| attemptUsesRelativeRankAndAlreadyActedHolders(String, String)[5] | 유지 | 삽8에 기루9로 이기는 예다. 이미 행동한 상위 보유 가능자를 아직 뒤에 남은 것처럼 취급하지 않는다. |
| absoluteFiftyPercentBaselineDoesNotVetoBetterMatchedResults() | 유지 | 기준 16승이 절반을 넘어도 같은 24판에서 20승과 정산 개선이 동반되면 인정한다. 1승 개선·음수 정산은 제외한다. |
| friendlyWinnerIsNotOvertakenForAnOrdinaryAttempt() | 유지 | 같은 트8이라도 지정 프렌드가 앞서 있으면 일반 승리 시도 후보를 만들지 않는다. 동료의 선을 지키는 반례다. |
