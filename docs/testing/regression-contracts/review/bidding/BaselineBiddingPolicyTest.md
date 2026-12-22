# mighty.ai.bidding.BaselineBiddingPolicyTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
+| opensAtThirteenInLongestSuit() | 유지 | 물패 4·2·2·2의 최장 문양별 13 개시와 상태 불변은 단순 비교군의 규약이다. |
| resolvesTiesAndExcludesJoker() | 유지 | 다리와 트 각 세 장 동률에서 조커를 제외하고 다리 우선으로 재현성을 지킨다. |
| passesAfterExistingOffer() | 유지 | 기존 13삽이 있으면 비교군은 트 네 장이어도 패스한다. |
| doesNotAutomaticallyDeclareDealMiss() | 유지 | 6칩 전부 물패는 딜미스 가능하지만 단순 비교군은 13끌로 고정한다. 실전 기준이 아니다. |
