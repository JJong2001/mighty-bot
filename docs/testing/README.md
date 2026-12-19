# 마이티 봇 테스트 운영

이 디렉터리는 엔진을 변경하지 않고 테스트를 리뷰하고 인수인계하는 진입점이다. [원리와 검증 범위](strategy-principles.md), [실패 사례](known-failures.md), [정리 기록](cleanup-log.md), [인수인계](handoff.md) 순으로 읽는다.

## 검사의 용도

| 구분 | 판정 기준 | 실패 시 |
|---|---|---|
| P0 규칙·연동 | 합법성, 점수와 지급액, 상태, 비공개 정보 분리, 브리지 | 전략 문제가 아닌 먼저 규칙·상태·연동의 위반을 재현한다. |
| P1 전략 회귀 | 어느 자리에 어떤 공개 근거로 어떤 결과를 지켜야 하는가 | 실제 입력, 역할, 후속 수와 허용 가능한 대안을 비교한다. |
| D 변경 감지 | 기준 배패의 수순·설명·정산 기록이 바뀌었는가 | 기존 스냅샷을 기계적으로 업데이트하지 않는다. 정산 우위 증명도 아니다. |
| X 실험·진단 | 기능 플래그에서만 보장하는 성질 및 읽기 전용 진단 | 기본값에서 같은 행동이라는 뜻은 아니다. |
| R 재작성 / M 통합 / V 보류 | 입력·단언이 부적절함 / 동일 계약을 중복 확인 / 근거 미충분 | 없애기 전에 무엇이 어디서 검증되는지 기록한다. |

대규모 대국은 일반 회귀와 목적과 비용이 다르지만, 이번 작업에서 기본 전체 실행 대상에서 제외하지 않는다. `@Tag("slow")`는 표식이지 자동 제외가 아니다.

## 실행

Windows PowerShell에서 JDK 17 설정 후 `engine`에서 실행한다.

```powershell
.\gradlew.bat test :bridge:check --continue --offline --console=plain
.\gradlew.bat test --tests '*MightyDrawJokerPlayTest' --offline --console=plain
.\gradlew.bat test --tests '*RuleBiddingPolicyTest.pairedUncertaintyDoesNotTreatSharedKittyVarianceAsBidVariance' --offline --console=plain
```

테스트 실패 뒤에도 브리지 검사를 끝내려면 `--continue`를 사용한다. 필터 실행과 전수 실행의 XML을 같은 집계에 섞지 않는다. 전수 실행 직후 `engine/build/test-results/test`를 각각 별도 위치에 보존하고, 테스트 후 빌드가 기존 실행 파일을 교체할 수 있는 활성화 작업은 실행하지 않는다.

```powershell
# 저장소 루트. 보존한 원본 XML 디렉터리를 각각 전달한다.
pwsh -File docs/testing/tools/Compare-JUnit.ps1 -Results ./after-xml -PriorResults ./before-xml -Output ./comparison -Revision <after> -PriorRevision <before>
```

테스트 정의와 매개변수·동적 실행 건수는 서로 다르다. JUnit XML의 `<failure>`에서도 단언 실패와 실행 예외를 나눈다. 시간 초과는 예외·메시지에서 확인된 것만 집계한다. XML이 없어 실행 자체가 중단됐으면 미완료로 기록한다. 쌍 비교는 클래스와 표시 이름이 각각 한 번만 나타날 때만 한다. 이름 변경과 삭제·신규, 같은 이름을 공유하는 매개변수는 Git/소스로 별도 확인한다.

## 새 검사 추가

1. 규칙이면 유일한 합법 결과를, 운영이면 공개 정보와 검증할 결과를 먼저 적는다.
2. 실제 배패나 공개 이력으로 검증할 때 `PlayTestFixture.replay`처럼 규칙 엔진으로 이력을 재생한다. 카드 카운팅만 검증하는 합성 입력은 그렇게 표기한다.
3. 실제 프렌드/야당 손패는 오프라인 재생 정답에만 쓴다. 추천 입력은 해당 좌석 공개 정보와 자기 손패다.
4. 전략 원리와 카드 한 장 선택을 구분한다. 복수 선택이 가능하다면 실제로 무슨 조건을 만족해야 하는지 단언한다. 유일한 답은 이유와 대조 반례를 남겨 정확히 단언한다.
5. 실전 정책과 공약 평가 경로의 선택이 모두 중요한 경우 두 경로를 각각 확인한다. 신규 정책 가설은 실험 표시를 유지한다.


```powershell
# Windows PowerShell 7 + Node; tracked test sources and the completed execution CSV.
node docs/testing/tools/Catalog.cjs . ./comparison/runs.csv <tested-revision> ./docs/testing/test-catalog.csv
```

The catalog intentionally distinguishes source-reviewed rows from automated inventory. Static assertion names are not strategy adjudication, and a row without a matched execution is not assumed to have been skipped or passed.

검증 기준·실행 결과와 세 장시간 검사 제외 범위는 [최종 검증](verification-results.md)을 참고한다.
