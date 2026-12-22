# mighty.ai.play.ObservationReuseTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| repeatedCandidateMetricsAreMeasured() | 유지 | 곱노 막자리 트9의 통제 손실과 강제 점수 노출을 40회 계산한다. 반복 계산이 줄어도 재사용 전후 값과 실제 선택 및 추적 결과가 같아야 한다. |
| privateBuriedCardsAndDifferentObservationsNeverShareResourceResults() | 수정 | 끌5에 끌234를 들고 트2를 버릴 수 없었다. 끌을 삽으로 바꾸고 합법성을 확인해 트A를 묻은 경우와 외부에 남긴 경우의 트K 노출 차이만 비교한다. |
| policyAndTraceRemainEqualAcrossRolesAndFollowingPositions() | 유지 | 주공 자리를 돌려 삽K프 공개 후 트를 따르는 관측을 대조한다. 같은 추적을 반복해도 계산량이 늘지 않고 역할별 선택이 보존돼야 한다. |
