# mighty.game.bidding.LegalBiddingActionsTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| openingOffersEveryContract() | 유지 | 첫 입찰 8단계와 문양 5종은 총 40개이며 패스가 없다. |
| nineteenNoTrumpAllowsOnlyTwentyAndPass() | 유지 | 홉노 다음에는 20의 다섯 종류와 패스만 남는다. |
| twentySuitEndsAuction() | 유지 | 풀삽은 동수 노 경쟁을 막는다. |
| twentyNoTrumpEndsAuction() | 유지 | 풀노는 더 높은 응수 자체가 없다. |
| finishedAuctionHasNoActions() | 유지 | 끌13도 네 패스로 낙찰되면 후보가 사라진다. |
| generatedActionsAgreeWithSubmission() | 유지 | 모든 첫 공약에 대한 후보 생성과 실제 제출 허용을 교차 검증한다. |
| contractBoundaries() | 유지 | 13과 20은 포함하고 12와 21을 배제한다. |
| openingCanDeclareDealMiss() | 유지 | 저점 6칩의 첫 선언에는 딜미스까지 41개, 5칩이면 제외한다. |
| distinguishesOwnOfferFromOthers() | 유지 | 상대 삽13만 있을 때와 본인 선언 후 재차례 때의 딜미스 자격이 다르다. |
| fullContractBlocksDealMiss() | 유지 | 풀삽 이후에는 낮은 손패여도 딜미스 기회가 없다. |
