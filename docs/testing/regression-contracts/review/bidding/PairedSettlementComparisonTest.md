# mighty.ai.bidding.PairedSettlementComparisonTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
+| interruptedComparisonCannotChangeTeamsOnOneWindfall() | 유지 | 대박 한 번으로 전환하지 않고 두 번 연속 개선한 경우만 중단 시 허용한다. |
| threePairsEnterNormalRiskCheckButZeroGainIsNotAnImprovement() | 유지 | 세 쌍의 비교 가능성과 이득을 구별하고 차이 1·2·3의 하한 및 불일치 처리를 본다. |
| uncertainFriendComparisonKeepsTheOperationalDefault() | 유지 | 프렌드 수익의 급등락이 큰 여덟 쌍에서는 기본 계획을 유지한다. |
| consistentImprovementCanReplaceTheDefault() | 유지 | 세 쌍 모두 4칩 증가하는 명확한 개선을 허용한다. |
| unpairedOrInsufficientSamplesCannotJustifyChangingThePlan() | 유지 | 짝이 없거나 한 번뿐인 100칩 이득은 판정 근거가 되지 않는다. |
