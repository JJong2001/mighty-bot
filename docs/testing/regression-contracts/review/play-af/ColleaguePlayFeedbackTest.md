# mighty.ai.play.ColleaguePlayFeedbackTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
| looksForJokerFriendInSideSuitWithFiveTrumpsHeadedByAceKingQueen() | 수정 | 트 AKQ78로 마이티를 낸 뒤 조커프는 외부에서 찾는다. 삽 전원 무문양은 묻기와 자리 수를 고려하면 불가능해 일반 추종으로 고쳤다. |
| takesFriendsSideReturnWithKingWhenTheOppositionHasNoTrumpLeft() | 유지 | 야당인 내가 다리 기루 없이 트 AKJ를 들면 조커프의 트6에 K로 받는 기존 수를 확인한다. |
| keepsTheUsualCheapWinnerWhenTheOppositionStillHasTrump() | 유지 | 야당 기루가 남은 변형은 같은 트6에 J로 받고 상위를 남긴다. |
| savesJokerWhenMightyCanCoverItBehind() | 유지 | 주공 다리T 뒤 마이티프가 나올 여지가 있어 야당 조커를 아끼고 3으로 따른다. |
| stillUsesJokerForThePointTrumpWhenMightyHasBeenPlayed() | 수정 | 주공이 이미 마이티를 냈을 때 마이티프 지정과 솔 공개 상태가 충돌했다. 솔로 일치시켜 다리T를 조커로 잡는 경계를 보존했다. |
