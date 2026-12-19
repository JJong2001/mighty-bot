# 마이티 핵심 전략 회귀 검사

정상 입력·정상 정책 경로에서 보이는 결과를 우선한다. 프렌드/야당의 입력은 자기 패와 공개 이력이다. 구체적인 배패·자리는 이름이 같은 전략의 반례까지 보호할 때만 고정한다. 모든 전략이 보편적으로 검증됐다는 뜻은 아니다. 하위 계산 및 실험의 경계는 strategy-protection-audit.md를 본다.

engine 폴더, JDK 17에서 실행한다. 아래 재현 명령의 F 자리에 표의 클래스 또는 클래스.메서드를 넣는다.

    gradlew.bat test --offline --tests "*F"
    gradlew.bat testCore --offline --continue

| ID | 보호 이유 / 적용 조건·예외 | 우선 재현 대상 | 실패 해석 / 확인 상태 |
|---|---|---|---|
| BID-01 | 10장 입찰, 바닥 전·후의 합법 범위는 별개. 무리한 패스/상향 예외 | LegalBiddingActionsTest, ContractChangeRulesTest, StrategicRoundIntegrationTest | 전이 단계·입찰 상한·공개 이력 누락. 부분 검사에서 이전에 보존, 최종 재검증 중 |
| BID-02 | 약한 메인/회수 부족이면 노기루를 유지하지 않는다. 완성된 사이드/연결 예외 | FinalNoTrumpControlTest.reportedSixteenClubDoesNotBecomeSeventeenNoTrumpAfterKitty, NoTrumpRebidRiskTest | 준비 기본값·후처리가 통제 조건을 놓침. 지정 반례 통과, 일부 live 재입찰 변동은 별개 |
| BID-04 | 실제 잔고·유한책임. 명목 득점과 실지급은 다른 값 | ActualChipSettlementTest.oppositionPaysAtMostItsBalance | 실잔고 제한 미적용. 명목값 모의 반례 거부 확인 |
| BID-06 | 기루 제거를 마이티/조커에 중복 의존하는 20 공약과 가능한 예외를 구분 | SuitedFullAdmissionTest, FinalNoTrumpControlTest, ReportedPreparationRegressionTest | 구조 손실 또는 합리적 17 후보 누락. B07은 의도적으로 빨간 상태 |
| DECL-01 | 확정 승구, 회수 보험, 카드 승격. 외부 상위가 남은 유일한 개발 문양에서 마이티/조커 목적이 다름 | MightyReturnDevelopmentTest.takesOnlyBrokenMainWithMightyWithoutSpendingClubAceOrJoker, ControlPlanRegressionTest | 선입과 문양 선택의 기회비용 누락. 조커 먼저 소진 반례 거부 확인 |
| DECL-02 | 물패 처리, 선 위임, 15~19노 허용 손실과 20노 별도; F07 옵션은 실험 | OneTrickSheddingPlayTest, NoTrumpTossCandidateTest, HighNoTrumpTest | 노기루 공약별 손실 허용치, 회수 타이밍 누락. 범위 부분 |
| DECL-03 | 노프렌드는 선언 합법과 수행 타당성 구분. 억지 합성 노프렌드를 전략 정답으로 보지 않는다 | PreparationFeedbackTest 및 blind-adjudication-01.md B11/B13 | 혼자 이길 수 있는 승구 및 상대 특수카드 위험. 범위 부분 |
| FR-01 | 높은 기루 반환; 자리·뒤 조커·남은 기루·반환 불가 반례 | RulePlayPolicyTest.friendReturnsHighTrump, FriendTenReturnTest, FriendThirdTrumpReturnTest, MightyFriendTrumpReturnTest | 낮은 패 일괄 선출·확정 반환 문양 미반영. 낮은 기루 모의 반례 거부 확인 |
| FR-02 | 노기루 반환 약속, 직전 선언과 실제 호출을 함께 읽는다 | MightyDrawJokerPlayTest, SupportFlowTest, PlayPolicyIntentTest | 확정된 반환 요청이 후처리에 밀릴 수 있음. 기존 반환 두 건은 엔진 인수인계 참조 |
| FR-03 | 주공의 확정 승구는 덮지 않는다. 현재 승리가 확정이 아니거나 독립 승구의 선 위임은 반례 | FriendAllyWinningTest.game12DoesNotRuffDeclarersWinningCard, FriendWinningFeedbackTest | 아군 상위 낭비. 합법적인 덮기 모의 행동 거부 확인 |
| FR-04 | 지정 카드 호출과 반환 문양·시점은 별도 판단. 알 수 없는 의도를 확정하지 않는다 | FirstFriendPromotionTest, FriendIntentAssessmentTest, PlayPolicyIntentTest | 지정 프렌드/호출 경로 및 과신. 기루 없이 숨은 뒤 재호출 대조는 미보강 |
| OPP-01/02 | 주공 무문양 반복 압박과 간, 역기의 통제 조건 | OppositionLeadPressureTest, OppositionStripControlTest, OppositionJokerTrumpAceTest | 프렌드에게 선만 넘기거나 기루를 못 끊는 경우. 범위 부분 |
| OPP-03 | 지금 공약 실패 확정이 가능하면 미래 점수와 맞바꾸지 않는다. 실패가 아직 불가능하면 보존이 반례 | OppositionJokerContinuationTest.usesTheLastJokerAtTheFailureLine, OppositionRuffFailureLineTest | 잡을 수 있는 실패선을 놓치거나 낮은 득점 구에 조커 소진. 모의 보류 거부 확인 |
| OPP-04 | 아군 점수 지원과 카드 보존, 뒤 자리·점수 카드의 차이 | RoleFeedbackTest, OperatingPlanTest, OppositionNextPositionTest | 후위 위협 추정과 점수 지원이 섞임. 공개 버림에 따른 보호 분담은 미보강 |
| DATA-01/02/03 | 숨은 패 변경에 동일 판단, 합법 행동, 실전·준비의 경로 일치 | StrategicRoundIntegrationTest.recommendationsDoNotUseHiddenHands, BoardBaselineTest의 3개 잔존 검사, PreparationExecutionParityTest, LegalActionsTest | 정보 누출, 게임 규칙 위반, 후처리 불일치. 잔존 Board 테스트 통과; H-01 별개 |

## 검출력 확인 범위

22개 선별 테스트에서 21개 통과, 기존 AllySupportComparisonTest의 별도 패배 방지 간 검사만 같은 결과로 실패. 여섯 보강 지점은 실제 정책/정산 출력을 먼저 기존 전략 단언으로 확인한다. 그 뒤 같은 단언에 합법인 낮은 기루·아군 덮기·과도한 노기루·실패선에서 보류·마이티 대신 조커·명목 부담을 각각 주입한다. 특정 단언 실패를 확인하므로 불법 입력이나 빌드 실패를 성공으로 세지 않는다. 출력 경계의 모의 결함이며 실제 엔진 바이트코드 변이율을 의미하지 않는다. 엔진 로직은 불변이다.

## 삭제와 정리 기준

- dee2ce1 이후 정의 12개, 과거 실행 86개 삭제. PlayPolicyCharacterization 60 + AllySupport 관측 8 + UncertainPointSupport 관측 8 + BoardBaseline 8 + PreparedEvaluationCompatibility 2다. Board의 한 혼합 메서드는 삭제하지 않고 재작성했다. Board의 비공개 정보 2개, Intent의 과거 공개 입력 재건, Ally의 전략 반례 3개, UncertainPoint의 D7→D3 연계는 그대로 실행한다. 참조가 없어진 기대값 파일 5개도 삭제했다.
- 원래 C 분류 73개의 전략적 의미 없음과 검수 근거는 historical-snapshot-review.md와 failure-audit.csv를 참고한다. 실패였기 때문에 뺀 게 아니라 미래 전략 변경에서 기존 행동의 동일성 자체가 기준이 아니기 때문이다.
- 이전 동일 준비 중복 3개와 D7 중복 1개는 각 브랜치 커밋에 별도 기록. 카드와 이유 재계산 14곳은 이미 통합했으며 테스트 수 제거로 세지 않는다. 이번에도 선언 높이·위치·특수카드에 따른 독자 반례와 긴 스트레스는 유지했다.
- 기준선 비교: docs/testing/tools/Compare-JUnit.ps1에 이전/새 JUnit XML을 넣어서 delta.csv를 생성한다. 같은 표시 이름의 여러 실행은 무리하게 일대일 동일 사례로 보지 않는다. 새 실패를 이전 분류로 덮지 않고 별도 표에 남긴다. 마지막 실제 통계는 최종 실행 뒤 갱신한다.
