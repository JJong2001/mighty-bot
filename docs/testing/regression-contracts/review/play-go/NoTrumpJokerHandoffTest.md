# mighty.ai.play.NoTrumpJokerHandoffTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| jokerIsNeededToKeepTheOnlyReturnCard() | 유지 | 닷노에 반환 신호가 없고 다리A만 있으면 조커로 다리K를 이겨 호출 문양을 돌릴 유일한 장을 남긴다. |
| aDifferentReturnDoesNotIdentifyTheJoker() | 유지 | 엿트에서 곱노로 바꿨는데 다리A 승자가 삽6을 돌렸다. 약속한 트가 아니므로 이 동작만으로 조커 보유자를 지목하지 않는다. |
| keepsTheJokerForAnUnannouncedFifteenWithAnotherDiamond() | 유지 | 다리7도 있으면 다리A로 이겨도 다리를 반환할 수 있다. 닷노에서 조커를 다음 회수에 남긴다. |
| answersTheSameCallByContract(int)[1] | 유지 | 14트에서 닷노로 변경해 트78도 반환할 수 있다. 다리A를 써도 연결이 끊기지 않는다. |
| answersTheSameCallByContract(int)[2] | 유지 | 닷트에서 엿노로 올린 신호가 있어 다리K를 A로 잡고 조커를 남길 수 있다. |
| answersTheSameCallByContract(int)[3] | 유지 | 엿트에서 곱노로 가도 트가 두 장이면 다리A가 유일한 반환 수단이 아니므로 일반 승구를 쓴다. |
| answersTheSameCallByContract(int)[4] | 유지 | 곱트에서 덜노로 올렸지만 다리A로도 막자리 승리가 보장된다. 조커는 다음 손실을 막을 수 있다. |
| answersTheSameCallByContract(int)[5] | 유지 | 덜트에서 홉노로 바꿔 한 점만 허용해도 다리A로 당장 점수를 잃지 않고 트 반환이 가능하다. |
| answersTheSameCallByContract(int)[6] | 유지 | 홉트에서 풀노로 올리면 첫 실점도 허용하지 못한다. 조커로 즉시 신분을 밝히고 다리A까지 남기는 분기를 구분한다. |
| returnsHeartsAndCanStillTakeAnotherLoss(int)[1] | 유지 | 닷노에서 다리A로 이긴 뒤 트8로 선을 연결하면 주공은 프렌드를 추정해 끌6을 맡긴다. 조커는 끌K와 J를 회수한다. |
| returnsHeartsAndCanStillTakeAnotherLoss(int)[2] | 유지 | 엿노에서도 트78 중 높은 8을 돌려 트A가 이기게 한다. 끌6 후 조커가 드러날 때까지 공개 확정과 추정을 분리한다. |
| returnsHeartsAndCanStillTakeAnotherLoss(int)[3] | 유지 | 곱노에서 트8 반환으로 협력이 보이지만 아직 조커가 나오지 않았다. 주공의 끌6 위임과 프렌드의 끌K 차단을 함께 본다. |
| returnsHeartsAndCanStillTakeAnotherLoss(int)[4] | 유지 | 덜노에서 트8을 받아 트A로 이긴 주공이 끌6을 넘긴다. 끌K와 J 두 점을 조커로 챙겨 이후 실점 여유를 보존한다. |
| returnsHeartsAndCanStillTakeAnotherLoss(int)[5] | 유지 | 홉노는 끌K와 J를 모두 놓치면 실패한다. 트8로 먼저 선을 준 조커프가 이 위험을 막고 주공은 그전까지 추정만 한다. |
