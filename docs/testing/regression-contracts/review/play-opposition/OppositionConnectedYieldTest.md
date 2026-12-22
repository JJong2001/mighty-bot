# mighty.ai.play.OppositionConnectedYieldTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| winsWithTheLowerConnectedTrumpAndKeepsTheNextWinner() | 유지 | 초구에 마쪼를 모두 없앤 대조 환경에서 다리9를 잡는다. AK·KQ·QJ에서 위의 카드가 다 빠졌다면 연결 중 낮은 점수로 이겨 다음 상위를 보존한다. |
| seesThePassedAceOnlyInTheKingFirstHistory() | 수정 | 솔 주공이 다리K에 지면 A 보유 가능성은 남되 추정 비중은 낮아진다. A로 이긴 반대 이력은 이미 A가 사라졌음을 추가 검증한다. 두 상황에서 T가 같아도 근거가 다르다. |
| replaysTheSameDealWithEitherTrumpHonor() | 유지 | 같은 배분에서 다리K로 먼저 이기면 다음 동료가 T를 싣고 A를 먼저 내면 3을 낸다. 야당 18점은 해당 배분의 수순 기록이며 솔 선택이나 초구 조커 낭비를 권장하지 않는다. |
| spendsTheCheaperSidePointWhenFiveOfSixCardsArePoints() | 유지 | 다리A를 낸 동료가 이길 때 끌K가 있으면 의무 추종한다. 끌이 없고 여섯 장 중 다섯 장이 점수라면 트A 승구를 지키며 다른 점수로 지원한다. |
