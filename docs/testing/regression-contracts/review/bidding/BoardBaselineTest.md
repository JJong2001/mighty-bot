# mighty.ai.bidding.BoardBaselineTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
+| sampledAndLivePreparationUseSamePlayOrderForSameDeal() | 유지 | 상대 엿트 이력 유무가 준비 결과는 바꿀 수 있어도 동일 배분의 좌석과 주공 첫 차례는 같아야 한다. |
| hiddenDealCannotChangeDeclarerInference() | 유지 | 주공 손과 바닥을 고정하고 나머지 배분 시드만 바꿔 추론·행동에 비공개 패가 새는지 본다. |
| hiddenDiscardCannotChangeFollowingSeatInference() | 유지 | 삽7과 삽2를 묻기와 보유 사이에 교환해도 다리A를 보는 다음 자리의 추론이 같아야 한다. |
