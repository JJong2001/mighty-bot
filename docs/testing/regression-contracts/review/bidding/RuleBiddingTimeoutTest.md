# mighty.ai.bidding.RuleBiddingTimeoutTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
+| expiresToPassOnlyWhenPassIsLegal() | 유지 | 시간 0에서 의무 개시는 합법 최저 입찰, 13다리 이후에는 패스 가능하다. |
| interruptedEvaluationLeavesNoBiddingWorkerAfterTheShortenedLimit() | 유지 | 100ms 제한에 합법 행동으로 복구하고 비딩 스레드가 남지 않아야 다음 딜과 분리된다. |
