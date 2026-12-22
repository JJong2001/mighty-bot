# mighty.ai.play.DiscardDefenseResourceTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
| sideCoverLossIsMeasuredInEveryContract() | 유지 | 트Q23은 A와 K를 견딜 최소 길이여서 다리 기루와 노기루 양쪽에서 작은 트도 지킨다. |
| surplusCoverIsNotReservedOnlyBecauseItIsLong() | 유지 | 트Q2357에서는 2를 버려도 상위 둘을 받을 수 있어 과보호하지 않는다. |
| losingTrumpDiscardKeepsItsIndependentRuffPurpose() | 유지 | 끌컴 조커에 트2를 써도 못 이겨, 다음 간 기회를 남긴다. |
| forcedSideFollowDoesNotInventAnIllegalRuffPreservationDiscard() | 유지 | 끌2가 있으면 끌컴에 추종해야 해 기루 보존과 무관하게 강제된다. |
| sideCoverAndRuffCostsUseNoOtherPlayersPrivateCards() | 유지 | 주공의 비공개 묻기를 트와 삽으로 바꿔 야당의 받침 비용과 실제 선택이 같은지 확인한다. 뷰 경계에 한정한다. |
| noSideVoidDoesNotGiveALowTrumpAnInventedImmediateRuffValue() | 유지 | 모든 외부 문양을 가진 트2에 즉시 간 가치를 부여하지 않는다. 비용만 비교하며 끌 추종 중 실제 투입은 불가능하다. |
| differentRelativeTopRanksNeedOnlyTheCoverOfTheirUnspentUppers() | 수정 | 삽 선출에 다리2를 합법적으로 버리도록 삽 보유를 없앴다. 다리K2와 K23에서 A를 받을 여분 차이를 본다. |
| traceAndReuseDoNotChangeTheDiscardResourceDecision() | 유지 | 끌컴에서 트2 낭비를 피하는 후처리가 추적 및 재사용 설정에 따라 사라지면 안 된다. |
| preservingCoverCannotAddThePointThatImmediatelyDefeatsTheContract() | 유지 | 곱트에서 3점이 이미 걸렸다면 다리K 받침을 살리려 점수를 더 얹어 확정 실패해선 안 된다. |
| anEnemyJokerDoesNotMakeANecessarySideCoverTheCheapestDiscard() | 유지 | 적 조커가 다리를 불러도 트Q23의 최소 길이는 그대로라 필요 받침을 우선 버리지 않는다. |
