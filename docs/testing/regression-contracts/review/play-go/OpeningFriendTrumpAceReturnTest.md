# mighty.ai.play.OpeningFriendTrumpAceReturnTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| usesMightyWhenTheOpeningFriendReturnsAfterDrawingWithTrumpAce() | 유지 | 초구프가 다리A로 기루를 뽑고 끌7을 돌렸는데 야당 K가 이긴다. 주공은 마이티로 잡고 조커로 다리컴을 이어간다. |
| doesNotSpendEitherSpecialWhenTheFriendHasASecuredTop() | 유지 | 프렌드 끌K가 이미 이길 때는 끌Q를 넣어 선을 맡기고 마이티와 조커를 모두 지킨다. |
| keepsJokerEvenWhenTheFriendDidNotLeadTrumpAce() | 유지 | 프렌드가 기루K로 이겼어도 끌7 반환에 야당 K가 서면 마이티가 필요하다. 기루A 소모만으로 조커 보존을 결정하지 않는다. |
| usesMightyWhenTheSameReturnArrivesOneTrickLater() | 유지 | 트A 승리를 한 번 끼워도 끌Q가 야당 K에 막혀 있다. 반환 시점이 늦어져도 마이티 회수와 조커 보존이 유지된다. |
| usesMightyOnAnotherSideWhenTheReturnClearsItsOnlyBlocker() | 유지 | 트A 다음 트8 반환에 야당 K가 나오면 마이티로 잡아 트Q를 승격시킨다. 같은 회수 판단을 끌에 한정하지 않는다. |
| winsWithAnOrdinaryCardWhenItCanBeatTheOpposition() | 유지 | 끌A가 나온 뒤 야당 J를 주공 끌K가 이긴다. 이 경우 마이티까지 써야 할 이유가 없다. |
