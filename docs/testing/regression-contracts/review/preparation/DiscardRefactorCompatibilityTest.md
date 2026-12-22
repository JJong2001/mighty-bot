# mighty.ai.preparation.DiscardRefactorCompatibilityTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| preservesRankingAndLimitedComparison(String)[1] | 유지 | 엿트 삽234J와 다리AK에서 단일 추천이 바뀌는지 탐지한다. |
| preservesRankingAndLimitedComparison(String)[2] | 유지 | 같은 엿트 패의 상위 8개에서 삽 정리와 끌K 보존안의 순위 변화를 찾는다. |
| preservesRankingAndLimitedComparison(String)[3] | 유지 | 삽234J 패의 전체 286조합 한도에서 하위 후보 순서까지 비교한다. |
| preservesRankingAndLimitedComparison(String)[4] | 유지 | 삽2를 6으로 올린 엿트 단일 추천의 숫자 민감도를 보존한다. |
| preservesRankingAndLimitedComparison(String)[5] | 유지 | 삽346J 변형의 8개 한도는 동점 물패 후보 잘림을 감시한다. |
| preservesRankingAndLimitedComparison(String)[6] | 유지 | 삽346J 변형의 전체 순서는 후보 수 제한과 무관한 변동을 찾는다. |
| preservesRankingAndLimitedComparison(String)[7] | 유지 | 닷다리 마이티·다리A·트KJ의 한 가지 버림을 기준화한다. |
| preservesRankingAndLimitedComparison(String)[8] | 유지 | 닷다리의 트 다섯 장과 끌27 처리 대안이 8개 안에서 바뀌는지 본다. |
| preservesRankingAndLimitedComparison(String)[9] | 유지 | 닷다리 전 조합 한도로 마이티를 보유한 패의 긴 꼬리까지 대조한다. |
| preservesRankingAndLimitedComparison(String)[10] | 유지 | 곱노 마쪼와 다리AKQ에서 트234 정리 여부를 포함한 첫 추천을 감시한다. |
| preservesRankingAndLimitedComparison(String)[11] | 유지 | 곱노 다리97과 끌A25 보존 대안이 상위 8개에서 재정렬되는지 본다. |
| preservesRankingAndLimitedComparison(String)[12] | 유지 | 곱노의 확정 승구가 많은 패에서 전체 후보 순위 변화를 감지한다. |
| preservesRankingAndLimitedComparison(String)[13] | 유지 | 풀노 끌AKQ와 총을 가진 마쪼 패에서 첫 선택 변동을 확인한다. 낙찰 타당성은 미검증이다. |
| preservesRankingAndLimitedComparison(String)[14] | 유지 | 풀노 트Q와 다리K를 남기는 대안 등 8개 제한 순위를 보존한다. |
| preservesRankingAndLimitedComparison(String)[15] | 유지 | 풀노의 전체 286조합 한도에서 총 묻기 포함 후순위 변경도 드러낸다. |
| preservesRankingAndLimitedComparison(String)[16] | 유지 | 엿트 QJT876과 조커에서 마이티 없는 단일 추천의 호환성을 본다. |
| preservesRankingAndLimitedComparison(String)[17] | 유지 | 같은 엿트 다리AK·끌KQ 보유 시 8개 한도에서 사이드 정리 순위를 본다. |
| preservesRankingAndLimitedComparison(String)[18] | 유지 | 엿트 삽 무문양 사례의 전체 순서를 확인한다. 모든 행의 해시는 리팩토링 비교용으로만 사용한다. |
