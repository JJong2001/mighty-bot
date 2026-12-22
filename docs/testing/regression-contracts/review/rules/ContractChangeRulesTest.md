# mighty.game.bidding.ContractChangeRulesTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| sameTrumpRaisesDependOnStageAndMinimumIncrease() | 수정 | 같은 문양 인상은 바닥 전 풀 한정, 바닥 후 기루는 2 이상과 노는 1 이상이다. 13·14도 범위에 추가했다. |
| fullAwardAllowsRepeatedSuitChanges() | 유지 | 풀삽에서 풀다리 뒤 풀노까지 변경할 수 있으나 강등과 플레이 중 변경은 금지된다. |
| respectsStageAndChangeDirection() | 유지 | 엿삽에서 동수 노 전환은 바닥 전만 가능하며 바닥 후 노에서 기루로 갈 때는 2를 높인다. |
| fifteenNoTrumpMaySwitchToSixteenSuitOnlyBeforeKitty(Trump)[1] | 유지 | 닷노에서 엿삽은 바닥 전, 묻기와 지정에는 곱삽부터다. |
| fifteenNoTrumpMaySwitchToSixteenSuitOnlyBeforeKitty(Trump)[2] | 유지 | 닷노에서 엿다리로 가는 한 단계 전환은 바닥 확인으로 닫힌다. |
| fifteenNoTrumpMaySwitchToSixteenSuitOnlyBeforeKitty(Trump)[3] | 유지 | 닷노 낙찰 뒤 트 전환 시 바닥 후 곱트는 가능해도 플레이에서는 금지된다. |
| fifteenNoTrumpMaySwitchToSixteenSuitOnlyBeforeKitty(Trump)[4] | 유지 | 닷노에서 엿끌은 바닥 전 가능하고 바닥 후 곱끌이 최소다. |
