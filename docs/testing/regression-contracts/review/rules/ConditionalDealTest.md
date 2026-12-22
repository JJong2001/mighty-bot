# mighty.ai.planning.distribution.ConditionalDealTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| friendsMightyIsNotSpentOnDeclarersOrdinaryTop() | 유지 | 트A가 이미 이길 때 초구 프렌드 마이티를 쓰지 않아야 이후 통제에 남는다. |
| consumedMightyIsNotAvailableForAnotherSupportRound() | 유지 | 다리3에 마이티를 썼다면 손에서 사라지고 후속 회수 자산으로 이중 계산되면 안 된다. |
| specifiedFriendDoesNotChangeWhenAnotherSeatWinsOpening() | 유지 | 다리A프와 마이티가 다른 자리이면 초구를 야당이 가져가도 지정 좌석은 유지된다. 노기루 자격을 검증하는 패는 아니다. |
| knownBuriedCandidatesShareTheSamePhysicalDeals() | 유지 | 같은 난수의 초구프와 다리A프가 배분을 공유하고 다리2와 A가 소모되는지 확인한다. |
| conditionsFriendAndKeepsEveryCardUnique() | 수정 | 53종만으로는 중복 추가를 놓치므로 53장 총량과 5인 각 10장 및 지정 프렌드·묻기까지 확인한다. |
| friendHoldingBlockersChangesThemIntoCooperativeWins() | 유지 | 끌 QJT 포함 일곱 장을 프렌드와 야당 사이에서 바꾸면 같은 끌AK 뒤의 방어 부담이 달라진다. 수순 모형 내부의 대조다. |
