# mighty.ai.bidding.AuctionDiagnosticsTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
+| independentDealsSharePublicLedgerAndTraceButNotTheCallerThread() | 유지 | 27칩과 팟3이 별도 작업 스레드에 같은 진단과 함께 전달되어야 비교 잔고가 섞이지 않는다. |
| expiredBatchCannotContributeAnAction() | 유지 | 이미 시간이 다 된 배분은 실행하거나 선택에 기여하면 안 된다. |
| separatesOmittedOffersFromUnselectedAndTimedOutOffers() | 유지 | 닷트 선택과 엿노 미선택, 곱삽 상한 배제와 시간 중단 사유를 구분한다. |
