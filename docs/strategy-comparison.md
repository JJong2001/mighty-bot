# 전략 비교와 재현 방법

기준 엔진은 064399b, 비교한 플레이 변경은 e49f099까지다. 시드는 1217이다. 정산은 게임 규칙의 RoundSettlement를 사용했다. 봇은 자기 패와 공개 정보로 카드를 고른다. 실험 도구에서만 배분을 고정하고 종료 후 역할을 집계한다.

## 역할별 교차 대국

| 방식 | 배분 수 | 주공 | 프렌드 | 야당 |
|---|---:|---:|---:|---:|
| 공약 평가용 정책에서 한 역할 전체를 교체 | 10,000 | 0 | −0.0048 | −0.0108 |
| 실전 정책에서 한 자리씩 교체 | 100 | 0 | 0 | +0.0867 |

수치는 변경 후와 변경 전의 해당 역할 한 자리당 평균 순칩 차이다. 첫 실험은 기존 정책으로 시작해 주공, 프렌드, 야당을 각각 교체한다. 프렌드가 없는 판에서는 프렌드 교체를 생략한다. 두 번째는 현재 정책에서 한 자리씩 이전 버전으로 바꿔 비교한다. 같은 판에 속한 자리들을 독립 표본으로 취급하지 않는다. 두 번째 실험의 배분당 평균 차이는 +0.0600, 평균에서 표준오차 두 배를 뺀 값은 −0.0683이었다. 실력 향상을 입증하기에는 부족하다.

두 실험 모두 무작위 손패에 15 공약과 프렌드 유형을 고정했다. 입찰로 주공을 뽑은 실전의 승률로 해석할 수 없다. 별도로 비딩부터 시작하는 연속 대국은 버전별 두 판을 실행했다. 두 버전 모두 최종 잔고가 6, 12, 68, 24, 90이었다. 이는 연결 검사 수준이다.

## 마이티 소진과 기루 전환

각 패에서 끌 456을 묻고 외부 40장을 1,000회 배분했다. 각 배분에 같은 좌석과 같은 초기 잔고를 적용했다. 아래는 공약과 프렌드를 직접 지정한 공약 평가용 정책의 **주공 평균 순칩**이다. 실제 입찰에서 해당 공약을 낙찰받는 확률과 패스한 경우는 포함하지 않는다. J도 위험을 측정하기 위해 강제로 운영했다.

| 사례 | 엿노 | 곱노 | 덜노 | 홉노 | 홉삽 |
|---|---:|---:|---:|---:|---:|
| H · KQJ | 29.036 | 29.872 | 20.164 | 6.852 | 2.298 |
| C · KQJT9 | 18.464 | 16.928 | 12.040 | 6.260 | 4.184 |
| F · KQJT8 | 20.388 | 20.288 | 13.016 | 1.380 | 4.144 |
| I · KQJ8 | 19.228 | 17.660 | 9.360 | −0.044 | 3.858 |
| J · KQT98 | 12.380 | 7.888 | 3.596 | −5.692 | 4.340 |
| K · KQJ98 | 16.120 | 14.140 | 6.552 | −1.456 | 3.546 |
| 총 보유 · 조커프 | 11.644 | 9.288 | 2.300 | −2.088 | −0.252 |
| 총 보유 · 마이티프 | 17.668 | 15.132 | 4.668 | −3.020 | 미실험 |

C와 F의 사이드는 다리 A2, 트 AK, 끌 A다. 총 보유 사례는 C의 끌 A를 끌 3으로 바꿨다. 나머지는 [운영 원리](mighty-strategy.md)의 패를 사용했다. H의 홉노 성공률은 22.2%, 홉삽은 28.0%였다. 성공률과 칩 수익의 순서가 다를 수 있다. 총 보유 곱노는 조커프 45.0%, 마이티프 57.0%였다. 홉노에서는 마이티프의 평균 순칩이 오히려 낮았다. 한 사례를 모든 공약에 확대하지 않는다.

## 재현

JDK 17로 저장소 루트에서 실행한다. 기준 버전의 신뢰할 수 있는 AI 클래스 JAR을 engine/build/base064.jar에 준비한다. comparePlay와 compareRoles는 이전 AI를 별도 클래스 로더에서 읽는다. chipSeries는 기준 클래스 경로를 우선하므로 규칙까지 비교하려는 경우가 아니라면 AI 클래스만 담는다.

~~~powershell
.\engine\gradlew.bat -p engine :compareRoles "-PbaselineJar=build/base064.jar" -Pseed=1217 -Pdeals=10000
.\engine\gradlew.bat -p engine :comparePlay "-PbaselineJar=build/base064.jar" -Pseed=1217 -Pdeals=100
.\engine\gradlew.bat -p engine :compareDrawRoutes -Pseed=1217 -Pdeals=1000
.\engine\gradlew.bat -p engine :chipSeries "-PbaselineJar=build/base064.jar" -Pseed=1217 -Prounds=2
.\engine\gradlew.bat -p engine :chipSeries -PpairedSeries=true -Pseed=1217 -Prounds=2
.\engine\gradlew.bat -p engine :evaluateStrategy
.\engine\gradlew.bat -p engine :mutationStrategy "-PpitClass=mighty.ai.planning.DrawDistribution" "-PpitTest=mighty.ai.preparation.MightyDrawPlanTest"
~~~

보고서는 engine/build/reports 아래에 생성된다. 같은 출력 경로로 다시 실행하면 이전 보고서가 교체된다. compareDrawRoutes의 deals는 패별 배분 수다. 위 설정은 7개 패, 39개 공약·프렌드 조합, 총 39,000판이다.

## 진단 읽기

java.util.logging에서 mighty.ai.contract와 출력 핸들러의 수준을 FINE으로 설정한다. AUCTION_RESULT에서 합법 입찰별 결과를 본다. 시간 제한이나 비교 후보 미포함은 실패 확정과 구분한다. BEFORE_KITTY, AFTER_KITTY, FINAL_SETTLEMENT, FINAL_PREPARATION 순으로 따라간다. 동일 행동 병합, 총 보존, 표본 부족, 동률, 주력 붕괴 위험과 정산 열세를 구분한다. 세부 사유가 없는 가지에는 NOT_SHORTLISTED 또는 NO_OPERATING_PLAN 같은 단계 수준의 기록이 남는다.
