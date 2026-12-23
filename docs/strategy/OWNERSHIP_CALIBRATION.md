# 공개 추론 검수 · 보유 확률과 실제 빈도

## 판 구성과 판정

공통판 e990a9e의 RulePlayPolicy로 5인 16 공약을 끝까지 재생한다. 매 판 주공은 0번, 지정 프렌드는 1번의 첫 카드로 고정하고 바닥 세 장을 그대로 묻는다. 공약·묻기·프렌드 선정의 실전 분포를 재현하지 않는다.

- 기본 400판은 무작위 200판과 조건부 200판이다. 각각 기루 네 문양과 노기루가 40판씩이다. 조건부는 기루 5장 이상, 노기루는 조커와 A 두 장 이상이다.
- 별도 100판은 기루 5장 이상이고 바닥에 기루가 없는 배패만 뽑았다. 기본 집단과 시드가 다르므로 집단 간 차이는 인과효과가 아니다.
- 3·6·9구 각 자리 출수 직전 관측에서 카드별 최고 추정 자리만 채점한다. 동률은 모두 포함한다. 자기 패·공개된 카드·확정 보유는 추정 집계에서 제외한다. 한 판에서 여러 행이 나오므로 원본 판 수를 병기한다. 오차는 평균 추정치에서 실제 적중률을 뺀 값이다. 스크립트의 95% 오차폭은 판별로 잔차를 합친 군집 표준오차의 정규 근사이며 30판 미만은 생략한다.
- 기루는 TrumpOwnership.ownerProbabilities 원값이다. 미확인 묻기 가능성도 오답 판정에 포함한다. 조커는 JokerBelief.relativeWeights의 합을 1로 맞춘 진단치다. 실제 묻힌 조커는 채점하지 않는다. jokerNT는 노기루 주공 가중치가 켜진 관측만 뜻한다.
- 묻힘 여부는 사후 분석에만 쓴다. 같은 판의 한 장이 여러 관측에서 반복될 수 있다. 플레이 선택이나 정산의 개선 여부는 이 검사로 알 수 없다.

## 재현

engine에서 JDK 17과 Node.js로 실행한다. CSV는 UTF-8로 저장한다.

```powershell
.\gradlew.bat :compileJava
javac -encoding UTF-8 -cp build/classes/java/main -d build/replay benchmark/mighty/benchmark/OwnershipCalibration.java
$run = @('-Xmx768m','-cp','build/replay;build/classes/java/main','mighty.benchmark.OwnershipCalibration')
java @run 400 | Set-Content -Encoding utf8 build/calibration.csv
java @run 400 burial | Set-Content -Encoding utf8 build/burial.csv
node benchmark/mighty/benchmark/ownership-calibration.cjs build/calibration.csv build/burial.csv
java @run 100 control | Set-Content -Encoding utf8 build/control.csv
java @run 100 control burial | Set-Content -Encoding utf8 build/control-burial.csv
node benchmark/mighty/benchmark/ownership-calibration.cjs build/control.csv build/control-burial.csv
```

## 결과 · 최고 추정치 90% 이상인 미확정 기루

| 조건 | 해당 판 | 판단 | 평균 추정 | 적중 | 차이와 95% 오차폭 |
|---|---:|---:|---:|---:|---:|
| 무작위 | 12 | 31 | 97.83% | 41.94% | +55.90%p (소표본) |
| 기루 5장 이상 | 66 | 262 | 96.94% | 60.69% | +36.26 ± 6.41%p |
| 위 집단 중 해당 카드가 묻히지 않은 경우 | 63 | 173 | 96.66% | 91.91% | +4.76 ± 6.19%p |
| 별도 기루 미묻기 대조군 | 46 | 148 | 96.99% | 95.95% | +1.05 ± 3.29%p |

조건부 기루 102회 오답 중 89회가 묻힌 카드였다. 예컨대 기본 시드 1에서 ♠5는 묻혔지만 9구 주공 외 네 자리에서 주공 보유를 98.77%로 평가했다. 비주공의 묻기 가중치가 0.3으로 고정된 반면 주공 가중치는 순회와 행동 신호에 따라 커질 수 있다. 실전 묻기 정책으로 빈도를 재기 전 일괄 하향은 보류한다. 전체 추정 구간에서는 기루 5장 이상 집단이 40.69% 추정에 44.06% 적중했다.

기본 400판 중 357판과 대조군 100판에서 채점 행이 나왔다. 나머지는 관측 시점에 채점할 카드가 없었다. 확정 보유 108행은 모두 일치했다. 노기루 주공 가중치가 켜진 무작위 20판 76행은 65.71% 대비 7.89%, 조건부 17판 97행은 77.87% 대비 100%였다. 조건부는 처음부터 주공에게 조커를 줬으므로 이 차이로 실전 가중치의 적절성을 판단할 수 없다.
