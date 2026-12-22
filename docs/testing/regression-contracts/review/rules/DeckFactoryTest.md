# mighty.game.deal.DeckFactoryTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| createsFiftyThreeDistinctCards() | 유지 | 중복 없는 53장이 배분의 전제다. |
| containsEveryOrdinaryCard() | 유지 | 52개 일반 조합을 각각 대조해야 누락 문양을 잡는다. |
| containsExactlyOneJoker() | 유지 | 조커는 1장만 허용돼 일반 카드 수 검증과 구별된다. |
| returnsUnmodifiableDeck() | 유지 | 기본 덱의 삭제·추가를 차단해 다음 배분 오염을 방지한다. |
