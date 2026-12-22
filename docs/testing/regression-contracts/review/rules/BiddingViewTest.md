# mighty.game.observation.BiddingViewTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| acceptsFivePlayerHand() | 유지 | 5인 최초 입찰은 손패 열 장으로 판단한다. |
| acceptsSixPlayerOpeningHand() | 유지 | 6인 개시의 여덟 장은 후속 플레이 손 크기와 다르다. |
| rejectsWrongHandSize() | 유지 | 두 형식의 손 크기를 뒤바꾸면 관측이 무효다. |
| rejectsDuplicateCards() | 유지 | 마지막 카드를 첫 장으로 복제하면 개수만 맞는 불법 손이다. |
| rejectsWrongActor() | 유지 | 다음 좌석1과 비참가자5 모두 개시자0의 판단을 대신하지 못한다. |
| rejectsFinishedAuction() | 유지 | 닷노 낙찰 후에는 더 이상 입찰 관측을 만들 수 없다. |
| copiesHand() | 유지 | 원본 손을 비워도 과거 입찰 패가 보존돼야 한다. |
| exposesOnlyFinishedResult() | 유지 | 첫 닷노만으로는 낙찰이 아니며 네 패스 후에만 결과가 생긴다. |
| allowsLowPlayerScore() | 유지 | 0·5·6·40 잔고를 원형 보존한다. 0은 관측 구조 경계다. |
