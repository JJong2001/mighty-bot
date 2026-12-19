# 보호 원리와 테스트 연결

표의 판정은 해당 원리의 전체 증명이 아니라 현재 확인된 검사 범위다. 클래스가 비슷해 보여도 맡은 단계가 다르면 중복이 아니다.

| ID | 보호할 원리 및 예외 | 테스트 / 구현 위치 | 확보 범위 |
|---|---|---|---|
| BID-01 | 10장 입찰, 바닥 전 변경, 13장 이후 준비의 공개 정보 경계를 구분한다. | `ContractStagesTest`, `ContractChangeRulesTest` / `RuleBiddingPolicy`, `ContractChangeRules`, `PreparationPlanner` | 엔진 단계 검증. 테이블탑 규칙이 같다는 별도 검증 필요. |
| BID-02 | 15노로 낙찰받은 뒤 수행 가능한 기루를 다시 찾는다. 메인이 무너지는 공약과 한두 번의 정상 피격을 구분한다. | `FifteenNoTrumpDefenseTest`, `NoTrumpRebidRiskTest`, `SuitedContestedRecoveryTest`, `SuitedFullAdmissionTest` / `MainSuitRisk`, `NoTrumpRebidRisk` | 일부 검증. 선택·버림·후속 실제 칩은 같은 배분으로 별도 확인. |
| BID-03 | 같은 배분에서 실제 정산을 짝지어 비교하며 완료 표본이 너무 적으면 무리하게 전환하지 않는다. | `RuleBiddingPolicyTest`의 표본 검사, `PairedSettlementComparisonTest`, `PreparedEndingPreferenceTest` / `BidExpectedScoreEvaluator`, `PreparedRoundEvaluator` | 작은 표본과 평가기 비교를 나눠 검증. 확장 표본 검사가 정책의 확장 호출까지 보장하지는 않음. |
| BID-04 | 실제 잔고·딜미스·유한책임·파산 규칙에서 칩을 계산한다. | `ActualChipSettlementTest`, `ChipProjectionTest`, `RoundResultTest`, 브리지 `policyParity` / `ChipEvaluation`, `RoundSettlement` | 각각 실제 지급, 전망, 결과 및 연동. |
| BID-05 | 상대 공개 입찰은 확정 보유가 아니라 추론 근거다. | `AuctionPosteriorDealsTest`, `AuctionHybridWeightsTest` / `AuctionPosteriorDeals` | 실험 기본 OFF. 실전 우월 성능을 검증한 것은 아님. |
| DECL-01 | 마이티 회수와 조커 문양 제거를 중복 계산하지 않고, 반환받은 문양에서 승격할 수 있으면 기회를 고려한다. | `MightyReturnDevelopmentTest`, `MightyDrawJokerPreparationTest`, `MightyDrawPlanTest` / `MightyReturnDevelopment`, `MightyDrawJokerPlan`, `MightyDrawPlan` | 부분. 마이티가 필요한 반례와 보험으로 남겨야 할 반례를 모두 보존. |
| DECL-02 | 확정 승구부터 소진하는 것과 친구 호출로 물패를 처리한 후 쓰는 것을 구분한다. | `NoTrumpJokerFriendTimingTest`, `OneTrickSheddingPlayTest`, `NoTrumpTossCandidateTest` / `NoTrumpJokerFriendTiming`, `NoTrumpTossPlay`, `OneTrickShedding` | 토스/물패는 개별 검증. F07은 두 실험 기본 OFF, 두 시점 스냅샷이 전체 수순 보장은 아님. |
| DECL-03 | 20과 15~19의 허용 실점이 다르며, 맞을 물패·회수 카드·프렌드 계획을 묶어서 본다. | `FinalNoTrumpControlTest`, `NoTrumpClubCallPromotionTest`, `PreparationExecutionParityTest` / `DiscardPlanExplorer`, `PreparationPlanner` | 일부 검증. 계획 후보와 최종 선택, 실전 실행을 혼동하지 않는다. |
| FR-01 | 기루 반환은 높은 카드가 기본이어도 자리와 뒤의 조커·외부 상위 때문에 10을 지킬 때가 있다. | `MightyFriendTrumpReturnTest`, `FriendTenReturnTest`, `FriendTrumpDrawContinuationTest` / `FriendReturnPlan`, `FriendStrategy` | 기본과 반례. 같은 10이라도 자리 변경은 별도 가치. |
| FR-02 | 노기루 공약 이력과 실제 호출·소진으로 반환 문양·반환 시점을 따로 해석한다. | `MightyDrawJokerPlayTest`, `FriendReturnTransitionTest`, `FullNoTrumpAwardReturnIntentTest`, `FriendIntentAssessmentTest` / `MightyDrawPlay`, `NoTrumpReturn`, `FriendIntentAssessment` | 기존과 신규 규칙 충돌(♦7/♦3). 공통 추론은 진단, 풀 반환은 실험 분리. |
| FR-03 | 주공/프렌드의 확정 승구를 불필요하게 덮지 않는다. 선을 옮겨야 할 때는 그 이유가 있어야 한다. | `MightyReturnDevelopmentTest`, `FriendAllyWinningTest`, `FriendWinningFeedbackTest` / `MightyReturnDevelopment`, `FriendFollowStrategy` | 한 카드 금지 대신 트릭 승자를 검사. 승격된 ♠9 확보 및 별도 ♠7 후속은 보호. |
| FR-04 | 지정 카드 호출과 상위 제거를 구별하고, 독립 승구가 있는 프렌드의 즉시 반환을 기계적으로 강제하지 않는다. | `FriendIntentAssessmentTest`, `FriendJokerSupportTest`, `DesignatedKingOpeningTest` / `FriendIntentAssessment`, `FriendStrategy` | 진단과 실제 선택 분리. 마이티가 돌려줄 기루가 없어서 숨는 장기 수순은 별도 합법 대국 검증 부족. |
| OPP-01 | 주공 무문양을 반복 공격하되 뒤에서 점수 카드가 간 당할 위험을 본다. | `OppositionLeadPressureTest`, `OppositionAttackPlanTest`, `OppositionRuffFailureLineTest` / `OppositionAttackPlan`, `OppositionLeadStrategy` | 기본/위험 반례. 합성 자료는 공개 무문양을 실제 추종 이력과 일치시킨다. |
| OPP-02 | 역기와 단순 기루 소모는 다르다. 여당 특수카드가 뒤집을 수 있으면 완전 역기가 아니다. | `OppositionAttackPlanTest`, `OppositionStripControlTest`, `OppositionJokerTrumpAceTest` / `OppositionAttackPlan`, `OppositionGuards` | 일부 검증. 미확정 조커를 야당이 가진 것으로 단정하지 않는다. |
| OPP-03 | 현재 공약 실패 확정이 미래 점수 욕심보다 우선이다. 실패 확정 뒤에는 추가 득점·백런을 검토한다. | `OperatingPrinciplesAuditTest`, `OppositionFutureForecastTest`, `OppositionAttackRefreshTest` / `OppositionFutureForecast`, `RulePlayPolicy` | 공통 전망·재평가 진단/실험과 기본 선택의 범위를 구분. |
| OPP-04 | 점수 지원/점수 보존, 간과 역간, 유리한 자리에 선 넘기기는 미래 승구와 실패 필요 점수에 따라 달라진다. | `OperatingSuitDefenseTest`, `OppositionNextPositionTest`, `ScoreOpportunityTest` / `OppositionFollowStrategy`, `OppositionFutureForecast` | 유리한 자리 자체는 점수를 포기할 이유가 아님. 모호한 야당 ♥J 기대값 보류. |
| DATA-01 | 실제 숨은 패는 대국 정답에만 사용한다. 같은 공개 정보와 자기 패에서 추천을 바꾸지 않는다. | `StrategicRoundIntegrationTest.recommendationsDoNotUseHiddenHands`, `CardLocationInferenceTest` / `ObservationFactory`, `CardLocationInference` | 통합본은 다섯 기루 타입 검사. 전체 숨은 정보 침투를 수학적으로 보장하는 것은 아님. |

보호 공백: 마이티 프렌드가 반환 기루 없이 숨은 뒤 재호출하는 경우, 야당 동료가 먼저 공개한 포기 문양에 맞춰 다른 문양을 지키는 경우, 마쪼 없이 마이티를 빼고도 선을 되찾을 수 있는 패와 없는 패를 각각 합법 반례 쌍으로 추가 검토한다. 새 가설을 기존 실전 회귀의 필수 정답으로 포함하지 않는다.
