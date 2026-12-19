# 마이티 엔진 수정 인계: 확정 11건 + 시간 의존 조사 1건

기준 체크아웃: 82968b7. 아래 ID는 `docs/testing/restructure-full-failures.csv`의 물리적 행 번호이며 실행기 재번호와 무관하다. #2/#8/#70은 판정 후 메서드가 이름을 바꿨다. 기대값은 해당 공개 상태에서만 적용한다. 카드 표기 S/H/D/C, JK=조커; 좌석 0–4. 각 명령은 `engine` 폴더의 Windows PowerShell/JDK 17 기준이다. 생산 경로가 미격리된 경우 확인된 호출 경계와 추적 지점만 적었다.

## #2 · 바닥 전 풀노 개시
- **실행:** `gradlew.bat test --tests "*BiddingExamplesTest.opensFullNoTrumpBeforeKittyWithBothSpecialsAndEstablishedHearts" --offline`
- **입력:** `engine/test/mighty/ai/bidding/BiddingExamplesTest.java`, 위 메서드와 `choose(hand,null)`. 첫 입찰, 바닥 없음, 40칩, SA SK SQ HA HK HQ HJ H10 H6 JK.
- **기대 → 관측:** 첫 20NT → 15NT. 사용자의 노프렌드 운영은 이 테스트에서 실행되지 않았으므로 이 재현의 독립 실패가 아니다.
- **확인 경계:** `RuleBiddingPolicy.choose/chooseUntil`의 BidOffer. 20NT 후보 생성 누락/순위/검증 중 어느 지점인지 미격리. 후보 목록과 최초 탈락 사유를 비교.
- **반례:** 마이티·조커·장문 제어가 없는 일반 긴 문양이나 바닥 회수에 의존하는 손에 20NT를 일괄 부여하지 않는다. 기존 `distinguishesIndependentReturns`와 #10의 15NT를 보존한다.

## #8 · 15♥ 상대, 16♣로 우회하지 않음
- **실행:** `gradlew.bat test --tests "*BiddingExamplesTest.passesOverFifteenHeartsWithTheAdjudicatedFourHeartHand" --offline`
- **입력:** 같은 BiddingExamplesTest의 해당 메서드. SK S9 S5 HJ H9 H8 H2 CA CK C6, 앞 15♥, 바닥 없음, 40칩.
- **기대 → 관측:** 패스 → 16♣. 옛 CSV의 16♥ 기대는 승인된 정답이 아니다.
- **확인 경계:** `RuleBiddingPolicy.choose/chooseUntil` 응찰 선택. 16♣ 후보 생성 자체와 패스 대비 채택을 분리 추적; 최초 잘못된 분기 미격리.
- **반례:** 15♥ 위의 모든 다른 문양을 금지하지 말고, 실제 독립 기루/회수가 있는 경쟁 손을 유지한다. 같은 손의 선입찰 판단은 별도다.

## #10 · 전개 가능한 스페이드의 첫 15NT
- **실행:** `gradlew.bat test --tests "*BiddingExamplesTest.opensAtFifteenNoTrumpWithTheDevelopableSpadeHand" --offline`
- **입력:** 같은 파일. 첫 입찰, SK SQ SJ S7 S6 S2 DA CA C2 JK, 상대 입찰/바닥 없음.
- **기대 → 관측:** 15NT → 15♠.
- **확인 경계:** `RuleBiddingPolicy.choose/chooseUntil`의 첫 제안. 입찰 평가와 후보 최종 선택을 나눠 확인; 최초 탈락 분기 미격리.
- **반례:** 단지 삽 장수나 조커 보유만으로 NT 전환 금지. #2의 풀노와 동일한 예외로 구현하지 않는다.

## #48 · 조커로 잡은 뒤 확실히 요청된 ♦를 높은 카드부터
- **실행:** `gradlew.bat test --tests "*MightyDrawJokerPlayTest.takesWithJokerAndReturnsTheVisibleRequest" --offline`
- **입력:** `engine/test/mighty/ai/play/MightyDrawJokerPlayTest.java`의 K/Q/JOKER 상수. 15NT, JK프 seat1, T1 SK 승, T2 SQ→seat3 SA 승, T3 3HA 4H4 0D8 1JK 2H5. seat1 남은 S9 D7 D3 H8 H9 C4 C5.
- **기대 → 관측:** JK 획득 및 live/trial 일치 통과; 다음 ♦7 → ♦3. #79와 동일 행이 아니다.
- **확인 경계:** `RulePlayPolicy`의 `MightyDrawJokerPlay.choose` 호출군. `MightyDrawJokerPlay.friend` 소스에는 요청 문양의 최대 rank 선택이 있으므로, 이것을 낮은 값을 직접 뽑는 원인이라고 단정하지 않는다. 함수 후보값, live 후처리, 최종 카드 사이 최초 변화를 추적. 이전 1e617ff 대조에서 높은 반환.
- **반례:** 같은 문양 따라내기를 요청으로 간주하지 않는다. `forcedFollowIsNotASuitRequest`, `doesNotSpendJokerWhenHoldingNoCardOfTheReturnSuit`, `jokerCallBlocksThisLineEvenIfAGivenHistoryShowsASignal`.

## #65 · 첫 낮은 사이드에 마이티 대신 비점수 기루로 간
- **실행:** `gradlew.bat test --tests "*PlayFeedbackRegressionTest.supportsOpeningWithWaterRuffBeforeMighty" --offline`
- **입력:** `engine/test/mighty/ai/play/PlayFeedbackRegressionTest.java`. 16♦, 주공 seat0 첫 ♣8, 지정 ♠A를 가진 seat1의 패 SA D2 D4 D5 S3 S4 H2 H3 H4 H5.
- **기대 → 관측:** 비점수 ♦ 간 → ♠A 소비. 사용자가 말한 반환은 실제로 선을 받았을 때만이고, 별도 `openingWaterRuffReturnsTrumpOnlyAfterItActuallyWins`에서 검증한다.
- **확인 경계:** `RulePlayPolicy.choose`가 프렌드의 낮은 일반 간 대신 마이티를 반환. 최초 후보/후처리 분기 미격리; `recommend`에서 간 후보와 특수 승구 결정의 최초 차이를 비교.
- **반례:** 상대가 이미 높은 기루를 올렸거나 낮은 간이 아군 확보를 보장하지 않는 다른 상태에 동일 우선순위를 강제하지 않는다.

## #70 · 야당의 낮은 간과 이후 다이아 공격
- **실행:** `gradlew.bat test --tests "*RoleFeedbackTest.oppositionRuffsWhenTheVisiblePartnerCardCannotWinThenAttacksDiamonds" --offline`
- **입력:** `engine/test/mighty/ai/play/RoleFeedbackTest.java`. 메서드의 전체 hands 다섯 줄과 묻음 C9 C10 CA를 `PlayTestFixture.replay`로 재생. 17♠, 지정 ♦5가 T1에서 seat3 공개. T1 0D2 1D3 2D4 3D5 4DA; T2 4H2 0C2 1H3 이후 seat2. 별도 합법 T2 완성은 2S2 3H8로 seat2 승리.
- **기대 → 관측:** 현재 ♠2 간 → ♦6 버림; 별도 승리 후 ♦ 선 → ♣ 선. 하나의 행에 독립 두 차이.
- **확인 경계:** 두 `RulePlayPolicy.choose`의 입력이 모두 합법 재생됨. 간과 승리 뒤 리드 후보의 최초 배제 분기를 각각 추적; 원인이 같다고 단정하지 않는다.
- **반례:** 현재 아군이 확정 승리하거나 뒤 상대가 강제적으로 덮는 프레임, 또는 간이 승리하지 않아 리드 권한이 없는 프레임은 강제하지 않는다.

## #75 · 6장 주력 반환에 마이티로 선 회수
- **실행:** `gradlew.bat test --tests "*RoleStrategyUpdateTest.highNoTrumpUsesMightyOnReturnToSixCardAceTenPrimary" --offline`
- **입력:** `engine/test/mighty/ai/play/RoleStrategyUpdateTest.java`. 17NT, ♣A 프 seat1, T1 0C6 1CA 2C2 3C4 4C5. T2 1D2 2D7 3D8 4D9 후 주공 seat0. DA D10 D3 D4 D5 D6 SA JK HA; 묻음 H2 H3 H4.
- **기대 → 관측:** ♠A로 입구를 받아 ♦A/JK 전개 보존 → ♦10. ♦10도 현재 구를 이긴다. 실패는 승리 여부가 아니라 이후 리소스 순서다. 후속 ♦A→JK는 이 장면에서 미실행.
- **확인 경계:** `RulePlayPolicy.choose` 마지막 자리 일반 승구와 특수 승구 중 선택. 주력 전개 증거와 후속 회수 평가에서 첫 차이 추적; 최초 원인 미격리.
- **반례:** 다른 문양/자원 배치의 일반 승구를 마이티로 강제하지 않는다. `MainSuitMightyRecoveryTest.winsWithOrdinaryOrJokerWhileKeepingMightyForRecovery`와 함께 검사.

## #79 · 다른 공개 경로에서도 ♦ 상위 반환
- **실행:** `gradlew.bat test --tests "*SupportFlowTest.jokerRecoveryReadsDeclarersFreeDiscardInsteadOfOldPrimary" --offline`
- **입력:** `engine/test/mighty/ai/play/SupportFlowTest.java` 해당 메서드 + `view` 헬퍼(공약 높이 상수 포함). NT, JK프 seat1. T1 0SK 1S2 2SA 3S3 4S4; T2 2H2 3H3 4H4 0D2 1JK. seat1 D3 D4 C2 C4 H5 H6 S5 S6.
- **기대 → 관측:** 이전 삽보다 주공이 자유롭게 버린 ♦가 우선, ♦4 → ♦3. 이전 1e617ff 대조에서 ♦4.
- **확인 경계:** live 최종 랭크까지 관측; #48과 공통 원인 여부 미격리. 유효 반환 문양, 우선권 분기, 후보의 순위 보존을 별도 기록.
- **반례:** `followingDeclaredSuitIsNotAFreeDiscardSignal`; `recoveryRequestEndsWhenDeclarerRegainsLead`. 모든 반환을 전역으로 최대값 처리하지 않는다.

## #92 · 20NT 계획은 잡히지만 실제 출수가 다름
- **실행:** `gradlew.bat test --tests "*DiscardPlanExplorerTest.sampledComparesFullBySettlementRatherThanStructuralRank" --offline` (두 번째 파라미터).
- **입력:** `engine/test/mighty/ai/preparation/DiscardPlanExplorerTest.java`; 13장 DA DQ CJ CA DJ DK S5 SA D4 C6 D7 CQ D6. 공개 순서 0:15NT, 1:16♥, 2–4 패스, 0:16NT, 1 패스. 40칩/팟0, `PreparedRoundEvaluator(() -> 0L)`와 실제 `createRound/resolvePreparation`으로 동일 계획 준비. 10장/바닥 구분은 메서드의 subList.
- **기대 → 관측:** 20♦→20NT, JK프, 7♦+마이티+연결용 ♣ 보존은 통과. 실제 `RulePlayPolicy.choose(replay.currentView())`가 ♦A/K/Q/J가 아니라 ♣A로 개막. ♣ 연결→JK→마이티 회수는 실제 플레이에서 미관측.
- **확인 경계:** `PreparedRoundEvaluator.resolvePreparation` 이후 라이브 첫 선택. 준비 계획의 openingLead/계획 전달값과 실제 추천의 첫 분기를 대조; 준비 자체의 공약 선택 실패로 되돌려 분류하지 말 것.
- **반례:** 동일 테스트의 첫 파라미터는 20♥. 정확한 묻기 카드 하나를 강제하지 않고 7♦와 연결 자원 유지; 모든 20NT 개막을 기루 신호로 덮지 않는다.

## #108 · 17♠ 후보에 가르친 ♥K 초구 경로를 포함
- **실행:** `gradlew.bat test --tests "*ReportedPreparationRegressionTest.structurallySupportsTheSeventeenSpadeRouteAfterAShortSideWinner" --offline`
- **입력:** `engine/test/mighty/ai/preparation/ReportedPreparationRegressionTest.java`. 15♠ 낙찰, 본 13장 S5 S8 S9 S10 DK DA HK C3 C6 JK HA HJ S3. 묻기 C3 C6 HJ, 후보 17♠ / **♠A 지정 프렌드** / ♥K 초구. ♠ 기루에서 실제 마이티는 ♦A이고 주공이 들고 있다. 기존 문서의 '마이티 프렌드' 표현은 여기서는 틀리며 픽스의 근거로 삼지 않는다.
- **기대 → 관측:** 인상 합법·HK 보유·`SuitFriendPlan.choose`의 SA 선택이 통과한 뒤 `DiscardPlanExplorer.explore`의 정확 조합이 없음. 20♠를 광고하거나 최종 17♠를 선택하라는 테스트가 아니다.
- **확인 경계:** `DiscardPlanExplorer.explore` 출력에 후보 없음. 버림 후보, 17♠ 구조 게이트, ♥K 개막 후보, 중복 제거를 순서대로 추적; 최초 누락 분기 미격리.
- **반례:** 15♠ 유지 후보를 보존. 약한 짧은 사이드 한 장만으로 후보를 전역 개방하지 말고 보유/프렌드/반환 계획 일치 검증.

## #109 · 합법 공약 변경 뒤 준비 캐시 불일치
- **실행:** `gradlew.bat test --tests "*StrategicRoundIntegrationTest.publishesOnlyActualContractChanges" --offline`
- **입력:** `engine/test/mighty/application/round/StrategicRoundIntegrationTest.java`. `deal(13,false)` 전체 53장 재생. 20♠ 낙찰→20♦→바닥 받고 20♠→전략 버림→FRIEND에서 20NT 발표→`service.advance`.
- **기대 → 관측:** 현재 20NT로 프렌드 준비 후 공개 이력 [20♠,20♦,20♠,20NT], 플레이 중 재변경 거절 → IllegalStateException('선택한 버림과 공약이 실제 준비 상태와 다릅니다.').
- **확인 분기:** `engine/src/mighty/application/round/RoundPreparation.java`, `chooseFriend` pending plan vs round (공약/묻기) 검증의 throw. stale preparation이 유지되는 최초 갱신/무효화 지점은 추가 추적; 단순 예외 삼키기나 불일치 검증 삭제 금지.
- **반례:** 공약 변경 없이 같은 준비를 이어가는 정상 전이와 이미 묻은 실제 카드 보존. 불가 전이/플레이 단계 변경의 거절은 유지.

## 별도 #98 · 시간 예산 의존 낙찰 이후 인상
- **실행:** `gradlew.bat test --tests "*NoTrumpRebidRiskTest.liveLedgerKeepsFifteenDiamondRatherThanUnconfirmedSeventeenOrTwenty" --offline`
- **입력:** `engine/test/mighty/ai/preparation/NoTrumpRebidRiskTest.java`. S7 SK D3 D5 D7 D9 DA C2 C7 CJ CQ CK JK, seat0 15♦ 후 네 패스, 각 40칩/팟0, 실시간 `PreparationPlanner.choose`.
- **판정과 관측:** 미확인 인상보다 15♦와 SA 프 유지. 실행에 따라 15♦/17♦가 모두 나왔으므로 위 11건에 넣지 않는다. 최초 원인은 미격리.
- **검증 계획:** `PreparedRoundEvaluator` clock 제어로 동일 합법 배분/후보를 고정한 다음 완료/중단/표본 부족 예산을 나누고 후보, 완료 쌍 수, 채택 사유, 최종 공약/프렌드를 저장한다. 실제 완료된 유리한 인상까지 일괄 금지하지 않는다.

## 검증 범위
선별 실패·재현 및 블라인드 판정 근거: `blind-adjudication-01.md`, `blind-adjudication-02.md`, `blind-adjudication-03.md`, `final-failure-disposition.csv`. `gradlew.bat testKnownEngineIssues --offline`는 별도 선별 묶음이며, 위 단독 필터와 실패 ID가 일대일로 동일하다고 가정하지 말 것(특히 #92 파라미터). 수정 전후 같은 필터 및 역조건을 함께 돌리고 기존 공개/본인 정보 제약을 유지한다. 새로운 Full 결과나 108건 전체 엔진 결함 판정은 아니다.
