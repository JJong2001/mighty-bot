# 테스트 정리 기록

기준: `46bf827`. 엔진 및 기존 런처는 변경 대상이 아니다.

| 대상 | 변경 이유 | 남는 검증 |
|---|---|---|
| `RuleBiddingPolicyTest.comparesMoreDealsForUncertainBids` | 객체 동일성 같은 실패를 피하고 10×10/100×10의 두 차원을 따로 검사한다. | 앞 10개 바닥 값 일치·후보 순서 반전·반복 결과의 값 동등성. 느린 E2E 계속 전수 포함. |
| `pairedUncertaintyDoesNotTreatSharedKittyVarianceAsBidVariance` | 비싼 대국 없이 공유 바닥 변동을 제거하고 짝차이를 검사한다. | 불확실/확실 두 사례 및 비교 방향 대칭. 실전 평가기 확장 호출 보장은 별도. |
| `FriendWinningFeedbackTest` ♠9 | 같은 국면의 동일 정책 단언을 중복 검사했다. | `FriendAllyWinningTest`가 ♠9와 관측 사실을 보존, 별개 ♠7 후속은 `FriendWinningFeedbackTest` 유지. |
| `PromotionFriendComparisonTest` 두 불변 non-null 단언 | 생성상 자동 충족하는 단언을 제거한다. | 샘플 단계·배분 시드·초구 검증 보존. 각 짝이 동일 배분인지 별도 보강 가능. |
| `OppositionLeadPressureTest` 두 사례 | 하트를 들고 이전 하트에 따라내지 않았던 불법 입력을 전체 배분으로 대체한다. | 아군이 간하고 다시 선을 확보한 상황, 프렌드 무문양 유무, ♥3/♥10 합법성. 새 입력이 기대 효과를 분리하는지는 실행·해설로 확인. |
| `OperatingPlanTest.jokerFriendAvoidsMightyAttack` | 조커가 손에 있는데 이미 공개된 지정 프렌드 상태를 합법 재생으로 교체한다. | 조커가 남고 프렌드는 미공개, ♠ 대안도 가지며 실전/평가 모두 반환에서 ♠를 피하는지 확인. |
| `MightyReturnDevelopmentTest` | “♠A를 안 낸다” 대신 일반 A/조커도 포함해 실제 구 승자가 프렌드인지 검증한다. | 확정된 프렌드 승구 보호. 실전과 공약평가 두 경로 검사. |
| `FriendIntentAssessmentTest` | 반환 신호 체크를 그대로 남기고 독립 승구·반환 시점은 별도 합법 재생을 추가한다. | ♠ 반환 요청과 독립 ♥A가 공존할 때 진단은 선택을 강제하지 않는다. |

추가 검토: 0초 위장 입찰 테스트는 별도 폴백과 입력·의도 차이를 확인하기 전에 삭제하지 않는다. 전체 스냅샷과 실험 검사를 테스트 수 감소만을 이유로 제외하지 않는다.
