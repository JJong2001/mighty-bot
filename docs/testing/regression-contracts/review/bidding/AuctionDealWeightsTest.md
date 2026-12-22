# mighty.ai.bidding.AuctionDealWeightsTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
+| suitedAuctionPrefersSeveralWaysToSupportTheSuitWithoutExcludingBluffs() | 유지 | 엿트는 긴 트와 마쪼 동반 트 모두 설명할 수 있다. 위장 가능성도 0으로 만들지 않는다. |
| noTrumpPrefersCombinedIndependentTopsNotASinglePrespecifiedCard() | 유지 | 곱노의 독립 승구 여러 장을 마이티 한 장보다 강한 증거로 보되 마쪼 통제 없는 실제 입찰을 허용하는 검사는 아니다. |
| ignoresOwnBidsPassesAndLowOffersAndAvoidsCountingOneBidderTwice() | 수정 | 풀트 직후의 후속 응수는 불가능하다. 14다리 후 내 닷트와 상대 패스로 순서를 교정하고 동일인 증거 중복을 차단한다. |
| bankNormalizesKeepsPositiveSupportAndShrinksConcentratedEvidence() | 수정 | 곱트 뒤 동수 곱다리 대신 덜다리를 사용한다. 편중된 합성 배분 하나가 8표본을 지배하지 않도록 양수와 정규화 및 유효수 75% 구현을 검사한다. |
