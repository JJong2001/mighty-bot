# 전략 보호 범위: 경량화 검수

① 보호 확인 ② 부분 ③ 잘못된 검사 존재 ④ 확인된 테스트 없음 ⑤ 실험. ①은 지정 조건의 검사 범위이며 전략 전체에 대한 보증이 아니다. 세부 메서드·줄은 test-catalog.csv, 재현 결과는 failure-audit.csv를 참고한다.

| ID | 원리·경계 | 범위 | 대표 검사 / 구현 |
|---|---|---|---|
| BID-01a | 합법 입찰 높이와 수행 가능한 상한은 별개 | ② | LegalBiddingActionsTest, RuleBiddingPolicyTest / LegalBiddingActions, BiddingHandEvaluator |
| BID-01b | 10장·바닥 전·바닥 후에 허용하는 변경은 다르다 | ①·③ | ContractChangeRulesTest.fifteenNoTrumpMaySwitchToSixteenSuitOnlyBeforeKitty, StrategicRoundIntegrationTest.strategicAuctionToFinalScore / RoundService, ContractChangeRules |
| BID-02a | 15노 낙찰 뒤 기루 대안, 불필요한 인상 금지 | ② | FifteenNoTrumpDefenseTest, NoTrumpRebidRiskTest / PreparationPlanner |
| BID-02b | 약한 메인과 회수 부재를 동시에 고려, 높은 공약의 구조적 백런 | ②·③ | SuitedFullAdmissionTest, FinalNoTrumpControlTest / MainSuitRisk, NoTrumpRebidRisk |
| BID-03a | 같은 가상 배분·공통 바닥에서 정산 차이를 계산 | ① | RuleBiddingPolicyTest.pairedUncertaintyDoesNotTreatSharedKittyVarianceAsBidVariance, PairedSettlementComparisonTest / BidExpectedScoreEvaluator |
| BID-03b | 시간 예산과 합법 폴백 | ② | RuleBiddingPolicyTest, LegalBiddingActionsTest / RuleBiddingPolicy |
| BID-04 | 잔고, 유한책임과 실제 지급 정산 | ① | ActualChipSettlementTest, ChipProjectionTest / RoundSettlement |
| BID-05 | 입찰은 가능성 증거이지 확정 배패가 아니다 | ⑤ | AuctionPosteriorDealsTest, AuctionHybridWeightsTest / AuctionPosteriorDeals |
| DECL-01a | 기루 제거와 부기루 개발을 분리, 노기루 메인 통제 | ②·③ | ControlPlanRegressionTest, HighNoTrumpTest / NoTrumpOpeningPlanner |
| DECL-01b | 마이티와 조커의 회수·문양 선택 가치, 독립 회수 보험 | ② | MightyReturnDevelopmentTest, MightyDrawPlanTest / MightyReturnDevelopment |
| DECL-02a | 프렌드 호출, 선 위임, 물패 처리와 허용 실점 | ② | OneTrickSheddingPlayTest, NoTrumpTossCandidateTest / OneTrickShedding, NoTrumpTossPlay |
| DECL-02b | 승격 카드 즉시 사용과 조커프 먼저 호출/회수 비교 | ⑤ | NoTrumpJokerFriendTimingTest / NoTrumpJokerFriendTiming |
| DECL-03a | 15~19노의 허용 실점과 20노의 다른 완료 조건 | ②·③ | FinalNoTrumpControlTest, HighNoTrumpTest / PreparationPlanner |
| DECL-03b | 노프렌드가 친구를 대신할 실제 승구를 보장하는지 | ② | PreparationFeedbackTest, 공개 호환성 사례 / PreparationPlanner |
| FR-01 | 높은 기루 기본 vs 뒤 조커 위험·자리 예외 | ② | FriendTenReturnTest, FriendTrumpDrawContinuationTest / FriendReturnPlan |
| FR-02a | 노기루 반환 약속: 실제 공개 호출과 직전 공약 구분 | ② | MightyDrawJokerPlayTest, SupportFlowTest / MightyDrawPlay, NoTrumpReturn |
| FR-02b | 중간·20 공약 신호의 신설 실험과 기본 동작 구분 | ⑤ | FullNoTrumpAwardReturnIntentTest.usesEvidencedAwardInBothPlayPathsOnlyWhenEnabled / NoTrumpReturn |
| FR-03 | 확정 승구를 덮지 않음; 독립 승구를 만들면 예외 | ② | MightyReturnDevelopmentTest, FriendWinningFeedbackTest / FriendFollowStrategy |
| FR-04a | 지정 친구 호출과 상위 제거를 구별, 독립 승구·반환 시점 판단 | ② | FriendIntentAssessmentTest, DesignatedKingOpeningTest / FriendIntentAssessment |
| FR-04b | 기루 반환이 불가해 숨었다가 재호출하는 긴 수순 | ④ | 합법 전개 쌍과 관측 분리 필요. 특정 수순 정답 미고정. |
| OPP-01 | 무문양 반복 공격과 뒤 친구가 이기는 반례 | ② | OppositionLeadPressureTest, OppositionAttackPlanTest / OppositionAttackPlan |
| OPP-02 | 간·역간·역기를 구별, 여당 특수카드 안전 확인 | ② | OppositionStripControlTest, OppositionJokerTrumpAceTest / OppositionGuards |
| OPP-03a | 실패 확정 우선, 이후 추가 점수와 백런 | ② | OperatingPrinciplesAuditTest, OppositionAttackRefreshTest / RulePlayPolicy |
| OPP-03b | 피격/미래 승구 공통 전망, 확정 후와 전 점수 지원 | ⑤ | OppositionFutureForecastTest / OppositionFutureForecast |
| OPP-04a | 점수 지원·승구/기루 상위 보존과 자리 | ②·③ | OperatingPlanTest, OppositionNextPositionTest / OppositionFollowStrategy |
| OPP-04b | 야당 동료 포기 문양으로 보호 분담을 재판단 | ④ | 보호할 각 문양의 장수·탑과 새 공개 신호를 나눈 합법 반례 필요. |
| OPP-05 | 조커 압박/조커콜, 마지막 사용 가능 구분 | ② | JokerCallInferenceTest, JokerCallDiscardTest / Rules, OppositionFollowStrategy |
| DATA-01 | 숨은 배패 교환 뒤 같은 관측과 추천 | ① | StrategicRoundIntegrationTest.recommendationsDoNotUseHiddenHands / ObservationFactory |
| DATA-02 | 준비 평가와 정상 플레이 후처리 선택 일치 | ② | PreparationExecutionParityTest, CommonChoiceConsistencyTest / RulePlayPolicy |
| DATA-03 | 실제 합법 제출, 상태 경계와 공개 관측 | ①·③ | LegalActionsTest, RoundStateTest, PlayTestFixture.replay / RoundState |

미합의인 전략은 점수 가산이나 카드 한 장으로 고정하지 않는다. ④ 두 항목은 사용자가 원리는 설명했지만, 합법 대조 배패·정확한 공개 신호로 재구성하지 않은 상태다. 사용자 질문지는 기대값이나 실제 숨은 패를 포함하지 않는다.
