# mighty.ai.play.MainSuitMightyRecoveryTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| winsWithOrdinaryOrJokerWhileKeepingMightyForRecovery() | 유지 | 끌A프가 8을 반환하고 QJ가 나왔을 때 끌K나 조커로 승리한다. 끌이 주력이라고 확정할 수 없어 마이티를 남긴다. |
| keepsMightyWhenTheLongestSuitWouldStillBeBlocked() | 유지 | 끌9와 2에 QJ가 아직 남아 있으면 긴 끌도 일괄 소진되지 않는다. 끌K로 현재 승구를 잡는다. |
| observedTurns()[1] | 유지 | 63/4/4 트T 반환에서 주공이 마이티를 써야 다음 트A로 외부 K를 한 번 더 압박할 수 있다. |
| observedTurns()[2] | 유지 | 126/4/4 다리 KJ가 나온 자리에서 프렌드가 다리5로 주공의 간 여지를 남기는 과거 정책이다. 양쪽 고득점 수의 우열은 추가 확인이 필요하다. |
| observedTurns()[3] | 유지 | 255/3/3 삽 QT에 삽9로 추종해 마쪼를 기루에 쓸 선택을 보존한다. 뒤 주공에게 간 기회가 있는 국소 수다. |
| observedTurns()[4] | 유지 | 299/4/3 낮은 삽 공약에서 다리 QJ에 7로 따라 마이티와 삽8을 별도 자원으로 보존한다. |
| observedTurns()[5] | 보류 | 241/3/4 다리 JKQ가 쌓인 4번째 자리에서 다리3으로 주공의 간을 기대하는 기존 행동이다. 주공이 다리를 들고 있을 위험 때문에 마이티로 3점을 확보할지 판단을 기다린다. |
| observedTurns()[6] | 유지 | 31/4/1 마쪼 소진 뒤 트2로 간을 한 주공이 A로 기루를 뽑는다. 추가 특수 카드 위협이 없다. |
| observedTurns()[7] | 유지 | 57/5/5 다리J에 막자리 K로 승리가 확정된다. A 미출이라도 이길 때 K를 쓴다. |
| observedTurns()[8] | 유지 | 59/2/4 기루 다리K가 이미 나와 주공은 다리A로 처리한다. 조커를 남겨 후속 구를 지정한다. |
| observedTurns()[9] | 유지 | 68/2/3 프렌드의 트8 반환에 주공 트A로 선취한다. 마이티 소진 후 자기 조커를 보존한다. |
| observedTurns()[10] | 유지 | 112/2/2 초구프의 끌K를 끌7로 따르고 자기 A와 마쪼를 보존한다. 현재 K보다 높은 일반 카드는 내 손이다. |
| observedTurns()[11] | 유지 | 254/3/2 초구프가 K에 이어 트J를 냈다. 주공이 마이티를 기루에 써 트A를 남기는 기존 회수다. |
| observedTurns()[12] | 유지 | 63/5/1 앞선 트T에 마이티를 쓴 동일 수순의 다음 구다. 트A로 QJ의 승격 시도를 이어야 한다. |
| observedTurns()[13] | 유지 | 205/3/2 다리5 반환에 주공 직후 자리라 뒤에 J가 남을 수 있다. 0점이라도 다리A로 선을 잡아 마쪼를 남긴다. |
| estimatesTheBlockerWithoutUsingAnotherPlayersHand() | 유지 | 63번에서 외부 트K 편중과 마이티 선사용의 추가 소진 기회를 자기 정보만으로 계산한다. 13/19는 이 관측에 고정된 모델 값이다. |
| moreUnseenClubsCanMakeTheTrumpSuitProjectionNegative() | 유지 | 112번에서는 외부 끌이 많아 한 번 더 돌려도 남을 위험이 높다. 63번의 마이티 우선과 다른 방향을 검증한다. |
