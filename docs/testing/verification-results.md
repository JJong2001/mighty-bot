# 실행 범위와 결과 비교

## 병합본 기준 실행

| 기준 | JUnit 실행 | 통과 | 단언 실패 | 기타 실행 예외 | 시간 |
|---|---:|---:|---:|---:|---|
| 병합 전 `1e617ff` | 1,872 | 1,685 | 병합 전 XML 실패 합계 187 | 합계에 포함 | 약 69분 |
| 병합본 `46bf827` | 1,970 | 1,776 | 192 | 2 | 1시간 6분 41초 |

병합본 브리지의 `decisionStatusCheck`와 `policyParity`도 통과했다. 정적 정의 수는 병합 전 222개 Java 파일의 1,491건, 병합본 230개 Java 파일의 1,550건이다. 정의 수와 매개변수별 실제 실행 수는 다르다.

동일 클래스·표시명으로 정확히 연결한 병합 전 → 병합본 검사에서 통과→실패 11건, 실패→통과 6건, 계속 실패 170건이 관측됐다. 신규/이름 변경 101건, 삭제/이름 변경 3건, 같은 이름이 겹친 집계 그룹 26개는 1:1 회귀로 단정하지 않는다. 시간 예산이 있는 입찰·준비 검사의 단회 결과 차이도 엔진 회귀로 단정하지 않는다.

## 이번 최종 확인에서만 제외한 세 건

아래 검사는 병합본에서 통과했고, 테스트·엔진·기본 Gradle 설정 모두에 그대로 남아 있다. 정리 후 재검증에서만 제외하므로 새로 통과했다고 표기하지 않는다.

| 검사 | 병합본 소요 | 결과 |
|---|---:|---|
| `StrategicRoundIntegrationTest.strategicPoliciesCompleteAllTrumpCandidates` | 15분 57초 | 기준 통과 / 최종 미실행 |
| `MatchSessionTest.currentUiSessionCompletesTwentyRoundsAndRecordsCurrentEngine` | 4분 47초 | 기준 통과 / 최종 미실행 |
| `NoTrumpUpgradeTest.comparesSeventeenNoTrumpAfterFifteenAwardWithFixedDiscards` | 4분 24초 | 기준 통과 / 최종 미실행 |

이번에 수정한 `RuleBiddingPolicyTest.comparesMoreDealsForUncertainBids`는 제외하지 않았다. 기준에서 실패(1,534.285초)했으며 후속 실행에서는 통과(150.869초)했다. 이 검사는 고정 손패의 재비교 연결을 검증하며, 폭넓은 입찰 성능이나 일반적인 실행 시간 개선을 보장하지 않는다. 공통 바닥 분산을 취소하는 판단은 별도의 빠른 단위 검사로 보호한다.


## 테스트 정리 후 검증

`c72730e`, 49분 56초. JUnit 1,969건 중 **1,777 통과, 190 단언 실패, 2 실행 예외**, 시간초과·JUnit 스킵 0. 위 3건은 실행 대상 밖이다. 브리지 상태 검사·정책 일치 검사 모두 통과했다. 기준도 동일 범위로 맞추면 1,967건 중 1,773 통과·194 실패다. 실행 +2는 신규 검사 2건이고 기존 검사 1건은 이름만 변경했다. 삭제한 테스트 정의는 없다. 정리 후 정의는 230개 파일, 1,552건이다.

- 동일 표시명으로 1:1 연결한 새 실패 0건, 실패→통과 2건, 계속 실패 181건이다. 이름 충돌 26그룹에서 실행 개수와 통과/실패의 그룹별 구성은 달라지지 않았다. 그룹 안에서 실패한 개별 매개변수가 모두 같다는 뜻은 아니다.
- 실패→통과: `comparesMoreDealsForUncertainBids`는 비교 대상 객체의 참조 동일성이 아닌 표본 구조와 값을 검사하도록 교정했다. `doesNotOfferThePointCardWhenAnEnemyCanRuff`는 불법 이력을 실제 합법 트릭으로 교체했다. 둘 다 엔진 개선이 아니다.
- 신규 통과: `pairedUncertaintyDoesNotTreatSharedKittyVarianceAsBidVariance`, `independentHeartWinnerDoesNotResolveTheSpadeReturnTiming`.
- 남은 실패 192건은 없애지 않았다. 가장 큰 그룹은 수순 스냅샷 60건, 입찰 정책 25건, 운영 계획 14건이다. 수순 스냅샷은 선택이 달라졌음을 감지하지만 그 선택이 전략적으로 나빠졌음을 단독 입증하지 못한다.
- 실행 예외 2건은 준비 단계에서 기루 프렌드 경로를 찾지 못한 `ReportedPreparationRegressionTest.callsTheTrumpFriendAfterAShortSideWinner`와 공약·버림 준비 상태 불일치 `StrategicRoundIntegrationTest.publishesOnlyActualContractChanges`다. 후자는 병합 전에도 발생했다.
- 소스 목록은 [test-catalog.csv](test-catalog.csv), 실패 전수는 [failed-executions.csv](failed-executions.csv)이다. 동적·매개변수 실행명 때문에 자동으로 소스 행에 연결되지 않은 실행은 245건이며, 별도 전달하는 `verification-evidence.zip`의 실행표에 그대로 남겼다. 개별 검토하지 않은 목적·통과 조건·유용성 분류에는 잠정 표시가 붙어 있다.

### 재현

`engine` 디렉터리에서 `.\gradlew.bat -I ../docs/testing/tools/Skip-ThreeForVerification.init.gradle test :bridge:check --continue --offline --console=plain`. 기본 전체 실행은 `-I …` 없이 실행한다. 테스트 실패로 Gradle이 실패 코드를 반환해도 브리지 2건은 각각 PASS를 확인했다. `verification-evidence.zip`은 문서에 커밋하지 않는 실행 자료 묶음이다.



실패 192건의 이력 분류: 병합 전부터 실패 168, 병합 시 처음 통과→실패 11, 병합에서 추가되었거나 이름이 달라져 직접 연결할 수 없는 검사 2, 표시 이름 충돌로 개별 연결 보류 11.
