# B08-R2 독립 검증 및 개인판 채택 심사

기준 `1c62bc8`, 개발 사본 `0cae3de`, 개인판 통합 `84a1d29`. 새 옵션 `mighty.experimental.noTrumpRebidPriority`는 기본 OFF. B08-R(`noTrumpRebidRevised`)도 OFF로 유지했다. 채택된 D15-R, D08-R2(플레이), D16, D17(후보), 기존 전략과 시간 제한은 그대로다. 푸시·실행기 교체·전체 회귀 검사 없음.

## 원본 파일럿 재현과 한계

4,096개 후보 배분에서 원본과 같은 768개 결과 행을 얻었고 행별로 모두 일치했다. 768은 후속 경쟁 두 설정 합계이며 독립 배분은 384다. 아래 298/384는 공격이 발생했다고 간주한 배분만의 수치다. 나머지 배분에서 정책 효과가 없다고 놓아 비가중으로 4,096을 분모로 쓰면 차이는 각각 −0.008, +0.059, −0.096, −0.009칩이며 **4,096판의 각 정책 절대 실칩 평균을 측정한 것은 아니다.**

| 최초 경쟁 | 후속 경쟁 | 공격 배분 | 현재 | B08-R | B08-R2 | B08-R2 − 현재 (배분 단위 근사 95%) |
|---|---|---:|---:|---:|---:|---:|
| 기존 | 기존 | 298 | +9.89 | +9.56 | +9.79 | −0.11 [−2.50, +2.29] |
| 공격적 | 기존 | 384 | +9.48 | +9.21 | +10.10 | +0.63 [−1.59, +2.84] |
| 기존 | 공격적 | 298 | +9.55 | +9.13 | +8.22 | −1.33 [−3.30, +0.65] |
| 공격적 | 공격적 | 384 | +9.20 | +8.87 | +9.11 | −0.10 [−1.83, +1.64] |

추가 86배분 합계는 +272/+358칩(+3.16/+4.16칩), 기존 진입 298배분은 −32/−395칩이다. 이 구분은 같은 상대가 강해진다는 의미가 아니라 **다른 입찰 기회 집단**을 구분한 것이다.

- 보관된 첫 응수는 현재 엔진을 매번 재실행한 결과가 아니다. A~P의 수를 재사용하고, 다른 세 명은 미리 패스 처리하며 지정 상대의 해당 문양 공격만 허용했다.
- `AuctionContinuation.finish`는 상대 추가 제안 한 번과 본인 응답 한 번으로 잘라낸다. `lightPolicy`도 실전과 동일하지 않다. 공격 가설은 실제 사람의 입찰 빈도가 아니다.
- 40칩씩, 팟 0, 대상 좌석 0에서 `ChipEvaluation.projection(..., me).immediate()`를 집계한다. 명목칩을 성과로 사용하지 않았다. 원본은 결과 정산에 기본 draw(고정 난수)를 쓰므로, 새 하네스의 배분별 공통 정산 RNG와 혼합하지 않는다.
- A~P에서 나머지 좌석의 실제 비공개 패와 바닥은 첫 응수에 전달하지 않았다. 가상 입찰의 생성과 정책으로 넘어가는 `BiddingView`는 별개다.
- 연구에서 시험하는 옵션은 응답 좌석에만 설정한다. 입찰 작업자 종료를 확인한 뒤 다음 좌석으로 넘어간다. 동일 공개 입찰에서 대상의 후속 정책과 운영이 같은 A·C는 준비·플레이 재생을 공유한다. B의 구 B08-R 후속 옵션은 별도 계산이다. 정책 설정은 `EvaluationOptions.snapshot()`에 포함된다. 캐시 적중 시 동일 결정이 여러 배분에 재사용되므로 판단 시간 요약은 고유 콜 벤치마크와 같지 않다.

대표 32개 배분(손패 A~P마다 경량 자연 진입 1개와 공격 가설 추가 진입 1개)에서 실제 입찰 엔진을 재실행했다. 경량 자연 진입 16개 중 같은 16기루는 6개였다. 추가 진입 16개는 실제 정책이 모두 패스했다. 대표 사례 진단이며 384개 전체 일치율이나 사람 기준으로 해석하지 않는다.

## 사용자 사례

A~P 첫 응수 16/16 재현(보관 B는 ♣7, 사용자 메모는 ♣8: 둘을 구별). E는 직접 17♦, G·H는 패스. C·J·P는 별도의 16노 낙찰 고정 검증에서 **R2 적용 뒤 17♦로 전환**. A는 같은 확인에서 **16노를 유지하지 않고 17♦로 전환**. 이는 R2의 첫 응수 규칙이 아니라 기존 실제 바닥 전 준비 경로의 선택이다. R2 자체가 C·J·P의 전환을 새로 구현했거나 A의 유지를 보장하는 것은 아니다. R2와 B08-R 기본값을 동시에 바꿔 가리는 수정은 하지 않았다.

## 검증 및 재현

- B08-R2 가드 7/7.
- Gradle 선별 38/39. `NoTrumpRebidRiskTest.liveLedgerStillAllowsASeventeenNoTrumpWithAnEstablishedSide`는 17노 기대 vs 16♣ 실제. 변경 전 `1c62bc8`의 격리 사본에서도 같은 실패를 재현해 그대로 보존했다.
- 브리지 `:bridge:policyParity`, `:bridge:decisionStatusCheck` 통과.
- 독립 실험은 기존 A~P와 별도 시드를 사용한다. 손패 4개 층(PASS_GUARD, BOUNDARY, PREEMPT, ENTRY)을 같은 수로 뽑는 진단 표집이며 자연 분포의 평균으로 해석하지 않는다. 각 판의 내 15노는 비교 시작 조건이다. 자연적인 내 첫 입찰이 15노였던 손패는 별도 집계한다. 상대가 16기루로 들어오지 않은 판도 실험 B의 분모에 넣는다.
- `B08R2Independent`의 `B_ALL`은 네 상대가 경쟁 가능, `B_SINGLE`은 최초 상대만 가능이다. 연구용 공격 가설은 기존 정책이 패스할 때만 추가한다. `A`는 16기루가 이미 공개된 비교로, 공개 출발 시 다른 세 자리를 패스로 둔다. 이후 동일 경쟁 횟수 제한은 적용하지 않는다. `forced`는 이 조건에서 최초 패스/16노를 따로 강제하고 이후 정상 정책을 사용한다.
- 별도 인수가 없으면 상대 입찰·플레이는 경량, 공약 전환·버림·프렌드 준비는 실제 경로다. `live full`을 붙이면 상대 입찰·카드 플레이도 실전 정책이다. 공격 추가 규칙은 하네스에만 있다.

```text
javac -encoding UTF-8 -cp $engineJar -d $out B08RReplay.java B08R2Pilot.java B08R2Checks.java B08R2Independent.java
java -cp "$out;$engineJar" mighty.ai.bidding.B08R2Independent 8 2 forced
java -cp "$out;$engineJar" mighty.ai.bidding.B08R2Independent cases b08r-user-hands.tsv
java -cp "$out;$engineJar" mighty.ai.bidding.B08R2Independent before b08r-user-hands.tsv
java -cp "$out;$engineJar" mighty.ai.bidding.B08R2Independent audit b08r-user-hands.tsv b08r2-pilot.tsv
java -cp "$out;$engineJar" mighty.ai.bidding.B08R2Independent 1 2 single live full
java -cp "$out;$engineJar" mighty.ai.bidding.B08R2Independent 8 2 natural
node B08R2IndependentSummary.mjs independent.tsv
```
