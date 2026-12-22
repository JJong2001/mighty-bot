# mighty.ai.play.OppositionJokerTrumpAceTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| keepsTrumpAceAndItsCoverWhenAnotherDefenderTakesTheTrickWithJoker() | 유지 | 동료 조커가 트A를 잡아도 엿다리 실패까지 멀다. 끌2를 버려 기루A와 받침을 남기고 나중에 다리K와 J를 잡는다. |
| followsLowWhenTheAlliedJokerItselfDesignatesTrump() | 유지 | 동료가 다리컴을 했다면 추종해야 한다. 다리J가 실려도 A는 다음 승구이므로 비점수 기루를 낸다. |
| stillFeedsAWeakPointTrumpToTheJoker() | 유지 | 트A를 잡는 조커에 다리T를 실으면 외부 상위가 많아 따로 이기기 힘든 기루를 점수로 바꿀 수 있다. |
| aceStillGoesInWhenItImmediatelyDefeatsTheContract() | 유지 | 홉다리는 트A와 다리A 두 점으로 즉시 실패한다. 미래 승구 보존보다 지금 동료 조커에 A를 싣는 것이 우선이다. |
| kingWithOneCoverDependsOnThePublicAce() | 유지 | 다리K4에서 A가 빠졌으면 4로 따라 탑을 남긴다. A가 살아 있으면 외로운 K를 지금 조커에 지원한다. |
| theAdditionalCoverKeepsTheKingAgainstTheSameUnseenAce() | 유지 | 외부 A가 있어도 다리K74는 4로 따른 뒤 7로 한 번 더 버틸 수 있어 K의 승격 기회를 지킨다. |
| keepsAceEvenWhenTheAlternativeIsAPointTrump() | 유지 | 다리AT만 남아 점수를 내야 하면 이후 독립 승구가 있는 A를 지키고 T를 지원한다. |
| submitsAceWhenItIsTheOnlyLegalTrump() | 유지 | 다리컴에 A 한 장이면 추종 의무가 탑 보존보다 우선한다. |
| singletonHonorRiskDependsOnWhichHigherTrumpsAreStillOut() | 유지 | 다리J4와 T4는 상위가 남아 있으면 점수를 챙기고 AKQ 또는 AKQJ까지 빠졌다면 4를 내 이미 승격한 점수를 보존한다. |
| oneRemainingCoverCanKeepQueenWhenTwoEnemyUpperRoundsAreUncertain() | 유지 | 다리Q74는 4를 내도 한 번을 더 버틴다. A 공개 여부만으로 AK가 차례로 나올 것을 단정해 Q를 버리지 않는다. |
