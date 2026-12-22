# mighty.ai.evaluation.PreparedComparisonTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| expandingAndShrinkingRetainsTheExactCompletedPrefix() | 유지 | 엿삽 초구프 동일 계획의 1→3→2 표본 변경에서 완료한 표본 객체를 재사용한다. |
| expandsVariablePairsEvenWhenMeanDifferenceExceedsFour() | 유지 | 38과 −28이 교대하면 평균 +5여도 편차가 커 추가 비교가 필요하다. |
| stableLargeAdvantageDoesNotNeedExpansion() | 유지 | 32건 모두 +6이면 차이가 일정해 확대하지 않는다. |
| closeAndUndersampledComparisonsRemainConservative() | 유지 | 32건 +4 근소 차이와 단 한 판 +12 모두 추가 검증해야 한다. |
