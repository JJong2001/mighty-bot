# mighty.game.bidding.DealMissRulesTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| evaluatesEveryCardInBothFormats() | 유지 | 딜미스의 T 반점·삽A 0·조커 음수 등 전 카드 가중치는 전략 가산점과 별도다. |
| combinesSpecialCardsAndTens() | 유지 | 6인 조커와 삽A, 트T의 합은 −0.5다. |
| rejectsWrongHandSize() | 유지 | 8장과 10장을 뒤바꾼 평가는 거부한다. |
| rejectsDuplicateCards() | 유지 | 같은 카드를 복제한 10장은 실제 배분이 아니다. |
| rejectsNullInputs() | 유지 | 형식·손패·카드 자체가 누락되면 자격을 계산할 수 없다. |
| fivePlayerEligibilityBoundary() | 유지 | 5인 트T만 있으면 1 미만이나 J는 경계에 걸린다. |
| sixPlayerEligibilityBoundary() | 유지 | 6인은 0 이하만 가능해 T가 있으면 불가능하다. |
| playerScoreBoundary() | 유지 | 두 형식 모두 5칩 지불 뒤 잔고가 남는 6부터 허용한다. |
