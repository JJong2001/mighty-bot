# mighty.ai.bidding.AuctionContinuationTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
+| allPassAfterOurOffer() | 유지 | 내 엿트 뒤 3·4·0·1 차례로 패스해 그대로 낙찰돼야 한다. |
| firstRaiseThenOurPassClosesWithoutReentry() | 유지 | 3번의 곱다리 뒤 내 패스까지 돌아와야 상대 낙찰로 종료한다. |
| firstRaiseThenOurRebidUsesNewPublicHistoryAndOnlyOwnHand() | 유지 | 상대 곱다리 뒤 차례별 자기 패와 공개 이력만 보고 곱노 재입찰해 낙찰한다. |
| openingPassNeverReentersEvenWhenAnOpponentRaises() | 유지 | 처음 패스한 나는 다른 사람 인상 뒤 재진입하지 않는다. |
| truthfulHeartKeepsAnOptionTheClubOfferCannotRecoverAtTheSameHeight() | 유지 | 엿끌 위장을 택하면 바닥 전후 모두 엿트로 동수 복원이 안 되는 비용을 확인한다. |
| insufficientTimeReturnsLegalPass() | 유지 | 경쟁 중 0초와 1ns 제한 모두 합법 패스로 복구한다. |
| interruptedRebidComparisonKeepsCompletedFifteenNoTrump() | 유지 | 닷삽 뒤 다리 KQ853으로 닷노 비교가 완료된 후 취소되면 그 선택을 보존한다. 직접 지정한 후보의 게시 순서 검사다. |
