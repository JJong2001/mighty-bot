# mighty.ai.play.MightyDrawPlayTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| continuesUntilMightyAppears() | 유지 | 삽 KQJT9는 9부터 시작할 수 있다. K로 시작한 다른 수순은 Q로 이어야 오신호가 없다. |
| ascendingLowWinnersDoNotAskForJoker() | 유지 | 삽8이 승리한 다음 9로 올라가면 조커프는 삽6으로 흘린다. 낮은 탑을 호출과 혼동하지 않는다. |
| signalsOnlyWithLegalDiscardAndRecoversDirectlyWhenPossible() | 유지 | 야당 마이티 승리 후 끌4에 조커가 나왔을 때만 다리2로 신호한다. 트4를 트A로 이길 수 있으면 직접 잡는다. |
| friendTakesAndReturnsThePublicDiscard() | 유지 | 조커프가 선을 잡은 뒤 자유 버림 다리2에 43 중 4를 돌린다. 73으로 바꿔도 7을 먼저 쓴다. |
| doubleSpecialFriendShowsMightyAndReturnsSpade() | 유지 | 마쪼프는 마이티를 일찍 보여 주고 삽5를 반환해 주력 운영을 연결한다. |
| behindDeclarerSavesJokerWhenAceAlreadyWins() | 유지 | 주공 뒤 조커프의 시점에서 이미 다리A가 앞선다. 4로 따라 조커를 낭비하지 않는다. |
| gunForcesJokerWithoutInventingASignal() | 유지 | 끌3 빵에 마이티가 이미 없으면 조커를 내야 한다. 반환 요청을 임의로 만들지 않는다. |
| forcedAceCannotBeReplacedByTheSignal() | 유지 | 주공이 트A 한 장뿐이면 조커가 이겼어도 강제 추종이라 다리2를 버릴 수 없다. |
| oppositionWaitsForLoadedPointsUnlessTheContractAlreadyBreaks() | 유지 | 곱노 2점만으로는 기다리지만 홉노는 즉시 실패를 만들 수 있다. 엿노도 K·T 위 마이티로 3점이면 잡는다. |
| ordinaryWinnerDoesNotOverrideTheMightyWhenJokerCanOvertake() | 유지 | 삽8에 두 점이 실렸고 뒤에 조커가 남아 있을 수 있다. 삽J 대신 마이티로 승리를 고정한다. |
| ordinaryJokerFriendDoesNotReadAnUnrelatedDiscard() | 유지 | 주공 트5 초구는 삽 강제 소모 증거가 아니다. 전용 회수 규칙을 적용하지 않는다. |
