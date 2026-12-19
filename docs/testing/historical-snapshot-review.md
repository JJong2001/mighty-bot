# 과거 출력 고정 실패 73건 검토

출발점: failure-audit.csv의 C 73건. 73은 실패한 실행 수이지 메서드 수가 아니다. 원래 전체 결과는 hardening-final-delta.csv를 본다. 아래에서는 과거와 완전히 같은 출력이라는 호환성 목표와, 합의된 게임 원리를 지켰다는 전략 목표를 분리한다.

| 과거 실패 | 소스와 실패 단언 | 남길 검사와 권장 조치 |
|---:|---|---|
| 60 | PlayPolicyCharacterizationTest.preservesActionsReasonsAndResults: 0.15.41 및 승인 델타 기준으로 50회 행동, 이유 문자열 해시, 최종 정산·프렌드가 완전히 같아야 함 | 전략 판정용으로는 빼고 역사 비교 전용으로 분리할 수 있다. 이 메서드 전체를 보존하되, Scenario.viewAtTurn과 그 데이터를 쓰는 PlayPolicyIntentTest는 건드리지 않는다. 새 점수 일치·합법성은 RoundState와 라운드 통합에서 별도로 검증한다. |
| 6 | BoardBaselineTest의 jokerFriendRecoveryExample, clubKingFriendExample, seventeenOperation, competingWithFiveClubs, sideAceReturnExample, comparesPreparationPathsOnSameDeal: BASELINE 문자열 비교 실패 | 5개는 역사 재생, 마지막 하나는 하이브리드다. comparesPreparationPathsOnSameDeal의 두 경로 순서 동일성 단언은 남긴다. 먼저 실행되는 path-A 스냅샷 실패가 지금은 뒤의 유효한 단언까지 막는다. 같은 클래스의 숨은 패/버림 독립성 2개는 유지한다. |
| 3 | AllySupportComparisonTest.observedTurns: 자연 입찰 12·288·445에서 당시 선택 카드 하나만 비교 | 관찰 레코드는 역사 비교. 같은 클래스의 변형 3개(상대가 따는 상황의 간, 외부 기루가 있을 때 사이드 A, 동일 승구 중복 계산 방지)는 각각 전략·평가 목적이며 유지. 특히 간 반례는 전체 XML에서 실패했지만 이 3건과 별개다. |
| 2 | UncertainPointSupportTest.observedTurns: 1/6/2, 6/9/2의 과거 선택 | 정확한 카드가 필수라는 근거 없음. 이 두 단언은 역사 비교 권장. 그러나 241/3/3과 241/3/4 연계 및 점수·공개 기루 여부가 다른 변형은 같은 문제가 아니다. 이번에는 동일한 241/3/3 D7 호출만 별도 동적 케이스에서 제거했다. 연결 검사에서 그대로 D7을 요구한다. 241/3/4는 원본 입력에서 앞좌석 ♦Q, 연결 재생은 ♦7이므로 두 검사 유지. |
| 2 | PreparedEvaluationCompatibilityTest.preservesSimulationResults의 고정 평균 정산과 성공 횟수 | 엔진 리팩터 때의 정확한 결과 호환성에는 유용하나 전략 개선 합격 기준은 아니다. 역사 비교 전용으로 분리 권장. 현재 생산 경로의 가시 정보·정산·성공률 테스트는 제거하지 않는다. |

분리할 경우 깨끗한 공식은 실패의 의미를 변경 감지로 격리하고, 기존 결과나 대국을 덮어쓰지 않는 것이다. 이번 검토에서는 73개를 일괄 삭제하거나 Full에서 제외하지 않았다. 안전한 첫 분리 대상은 60개짜리 동적 팩토리 하나다. 최종 Full XML에서 그 60건을 실행하는 데 합계 20.67초였으므로, 이 조치는 60개 실패 소음을 줄이는 데는 유용하지만 38분 테스트의 대체가 아니다.

## 중복 계산 정리

RulePlayPolicy.choose(View)는 recommend(View).action()이다. 같은 View에 대해 카드와 이유를 따로 묻던 6개 파일 14개 테스트에서 한 번만 계산하게 했다. 원래 카드와 이유 단언은 그대로다. 테스트 수는 이 변경으로 줄지 않으며 판단 호출 수만 줄어든다. 해당 14건 중 12건 통과, 기존 Full에서도 동일했던 2건(공격 기회 이유, 부기루 전환 카드) 실패. 바뀐 코드가 실패를 만든 것으로 분류하지 않는다.

D7 중복을 제거한 UncertainPointSupportTest 실행은 10→9건, 7 통과와 기존 역사 대조 2건 실패였다. D7→D3 연결은 통과했다. 두 범위 모두 전체 테스트를 다시 실행하지 않았다.
