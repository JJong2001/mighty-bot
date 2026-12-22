# 마이티 1,950건 개별 검수 인계

검수 시작 커밋은 4ead01f, 검사 변경 최종 커밋은 ecd7b6f다. 실전 엔진 변경은 없다. [검수표](review.csv)는 [기준 목록](a637fcd.csv)의 클래스와 메서드 및 실행 순번을 키로 삼는다. 문서 열의 경로는 review 폴더 기준이다. 각 행의 근거는 병렬 검수자가 읽은 검사 목적과 전제, 사용자 판단을 반영했다. 합성 국면도 포함하므로 모든 행이 완전한 대국 재생으로 입증된 것은 아니다.

| 기존 분류 | 유지 | 수정 | 삭제 | 보류 |
|---|---:|---:|---:|---:|
| 규칙·기반 |226|14|0|0|
| 기존 동작 |1434|158|1|3|
| 전략 원칙 |62|16|0|0|
| 비교 실험 |33|2|0|0|
| 판단 보류 |0|0|0|1|
| 합계 |1755|190|1|4|

수정에는 패 구성, 공개 이력, 검증 대상과 기대 수의 변경이 포함된다. 기존 동작을 유지한 경우에도 그 선택이 항상 최적이라는 의미는 없다. 특히 합법성 검사나 비교 실험의 통과를 전략 추천 근거로 쓰지 않는다.

## 실행 근거

전체 실행 중 검사 일부가 바뀌었다. 전체 1,949건 중 1,938건이 통과했고 11건이 실패했다. 이후 최종본에서 아래 여섯 클래스 123건을 다시 실행해 120건 통과와 3건 실패를 확인했다. [최신 합산표](ecd7b6f.csv)는 해당 클래스의 이전 결과를 교체한 것이다. 최종본 단일 실행 기록과 구분한다.

- JokerResourceDecisionTest의 다리4 중복과 RoleFeedbackTest의 취약한 곱삽 구성을 바로잡자 두 검사가 통과했다. OppositionTrumpEvidenceTest도 통과했다.
- OppositionTrumpCandidateTest에서 삽K 선사용을 요구하면서 새로 실패했다. OperatingPlanRoundTest와 RulePlayPolicyTest의 실패는 재현됐다.
- 합산 1,939건 통과, 10건 실패, 생략 0건이다. 과거 통과 1,949건 중 1건 삭제, 9건 실패, 1,939건 통과다. 기존 실패 1건은 보류 중이다. 별도 evaluateStrategy 24건은 모두 통과했다. 컴파일 성공, 전체 Gradle 작업 실패다.

재검증은 engine에서 `./gradlew.bat :testFull :evaluateStrategy --continue`로 진행한다. 저장소 루트에서 `node docs/testing/regression-contracts/Inventory.cjs engine/build engine/build/recheck.csv docs/testing/regression-contracts/ecd7b6f.csv`로 결과 차이를 확인한다. 별도 빌드 경로 사용 시 첫 인자를 실제 보고서가 있는 경로로 바꾼다. 검수표는 `./docs/testing/regression-contracts/Review.ps1`로 원본과 대조해 다시 만든다.

## 실패별로 다음에 확인할 판단

아래 앞 9건은 검사 변경 후 드러났다. 같은 원인이 두 곳에서 관측될 수 있다. 엔진의 과거 버전과 현재 버전 사이에 전략이 나빠졌다는 증거로 해석하지 않는다.

| 검사 | 기대와 관측, 다음 확인 |
|---|---|
| NoTrumpPlannerTest.connectedSpadesAndSideAcesCanPlayNoTrumpEvenWithoutTheGun | 마쪼빵이 없어도 삽 KQJ로 마이티를 유도하고 사이드 AK로 회수하는 경로가 있다. 계획 생성은 불가로 본다. 강제 소모 뒤 남는 승구와 회수를 함께 확인한다. |
| CardLocationInferenceTest.ordinaryDiscardOnSpadesExcludesMightyButJokerRemainsLegal | 삽 추종 의무가 있는 자리에서 다른 일반 문양을 버리면 삽 마이티도 배제해야 한다. 추론은 보유 가능성을 남겼다. 조커 사용은 별도다. |
| CardLocationInferenceTest.ordinaryDiscardOnSpadesRulesOutMightyBehindJoker | 같은 공개 이력에서 후속 마이티가 조커를 넘을 위험까지 남는다. 앞 검사와 같은 추론을 먼저 확인한다. |
| OperatingPlanTest.declarerUsesOrdinaryAceOnRepeatedSideReturn | 막자리에서 트A로 이길 수 있는데 다리A인 마이티를 쓴다. 실제 간이 나온 경우와 분리한다. |
| OperatingPlanTest.shortSidePointsAreFedBeforeWater | 트2 J Q에서 압박 자체는 했지만 J 대신 Q를 썼다. 연결 신호 순서와 지원 여부를 구별한다. |
| OperatingPlanTest.scarceSidePointWaitsForBetterOpportunity | 트2 K에서 승리 불확실 시 유일한 점수 K를 남겨야 하는데 K를 냈다. 앞 사례와 남는 점수 장수가 다르다. |
| OppositionTrumpCandidateTest.keepsConnectedAceKingSignal | 야당 삽 AK9에서 A를 선택했다. K로 주공의 조커를 유도하면 다음에 A를 지킨 채 9로 흘리거나 이길 여지가 있다. |
| RulePlayPolicyTest.usesJokerOnNinthTrickWhileFollowing | 마이티가 빠진 노기루 9구에 트2를 따라가는 야당이 조커 대신 트A를 냈다. 마지막 구에 조커가 무력해지므로 현재 승리와 다음 선을 함께 본다. |
| OperatingPlanRoundTest.followsTheOperatingPlanAcrossFriendSeats[9] | C0 엿삽에서 풀노로 바꾸고 17점으로 끝났다. 끌5에 마이티프가 잡고 끌A 후 끌2를 반환했다. 주공은 조커로 회수한 뒤 삽K Q 5를 냈고 야당 삽J에 끌K와 트K까지 실렸다. 프렌드에게 삽은 남지 않았다. 다리 반환 가능성과 주공의 조커 보존을 같은 배분으로 비교하기 전에는 한쪽 책임으로 단정하지 않는다. |
| NoTrumpClubKingDiscardTest.keepsClubKingAndCallsClubAceOnTheSameCandidate | 기존 33번. 다리69 끌9 묻기, 끌A프, 다리A 후 빵은 일치한다. 곱노 기대에 풀노 선택이다. 사용자 요청으로 공약 높이 판단은 보류한다. |

## 검수표와 실행표 이름 대응

| 원본 메서드 | 검수 후 |
|---|---|
| sampledPreparationNeverRanksAllDiscardCombinations | sampledPreparationKeepsTheAwardAndDiscardsThreeDistinctCards |
| allOrdinaryTopsNeedControlOverJokerTiming | connectedSpadesAndSideAcesCanPlayNoTrumpEvenWithoutTheGun |
| ordinaryVoidDoesNotExcludeMighty | ordinaryDiscardOnSpadesExcludesMightyButJokerRemainsLegal |
| spadeVoidBehindCanStillOvertakeWithMighty | ordinaryDiscardOnSpadesRulesOutMightyBehindJoker |
| declarerUsesMightyOnRepeatedSideReturn | declarerUsesOrdinaryAceOnRepeatedSideReturn |
| declarerProbesBlockedTrumpWithMiddleNumber | 삭제. 운영 자체가 성립하기 힘든 약한 기루로 특정 중간 숫자를 강제해 실전 판단 근거로 부적절하다고 사용자가 확인했다. |

## 전략 합의와 미결정 범위

- 곱트 마이티프에서 끌 AQJ5는 5로, AJT5는 J 또는 T로 호출하는 것이 사용자 의견이다. A부터 시작하는 대안은 동료 의견을 받아 비교한다. 이미 A를 낸 AQ5에서 Q를 쓰는 판단과 구분한다.
- 엿트 야당 트 Q2 조커는 프렌드 A에 한 점만 걸리면 2로 따른다. 다음에 주공 K가 나오면 조커로 잡아 Q를 승격한다. K가 나오지 않아도 바로 조커를 쓰라는 뜻은 아니다.
- 곱삽의 삽 AT9854 트23 다리2 잔여 패는 낙찰과 회수 근거가 약해 채택하지 않았다. 삽 AJT9854 트A 끌T3에서 끌T로 마이티를 부르고 삽 반환에 Q가 나오면 A로 잡아 빵으로 이어갈 수 있게 했다.
- 33번 외 보류 세 건은 현재 통과한다. FirstFriendJokerHandoffTest의 프렌드 삽K를 주공이 조커로 덮을지, MainSuitMightyRecoveryTest의 241판에서 다리 JKQ를 마이티로 확보할지, PointTrickRecoveryTest의 366판에서 다리 QT3에 K로 승부할지 확정하지 않았다. 검수표의 보류 필터로 세부 근거를 찾는다.
