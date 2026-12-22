# 3.5차 통합 검증 — 후보 복구와 B08-R2 재입찰

기준 엔진: `69ba489` (S06-R `38fff9a`, D04-R2 `b157011`, 복귀 가드 포함). 이 자료는 연구 전용이며, 모든 실제 옵션/시간 제한/실행기는 불변이다.

## 정책과 표본

A 현재(default); B A+S06-R; C A+D04-R2; D A+둘, E D에서 B08-R2 OFF. 기존 B08-R OFF. 다른 좌석은 항상 A 옵션. 각 반사실에서 40칩×5, pot 0의 동일 좌석/배분, `ChipEvaluation.projection(..., me).immediate()` 실제 칩. 오직 해당 참가자의 10장과 공개 입찰을 실제 입찰기에 제공하고, 바닥 이후 13장만 준비기에 제공한다. 나머지 비공개 카드는 대국 실행과 정산에만 사용한다.

- ARCH: 98412978/0의 역사적 재배분 원본. 15NT→상대 16C, 타 3좌석 패스의 조건부 입찰; 현재 10초 첫 응수 및 이후 공통 경량 경쟁, 실제 바닥 전 계약→바닥/버림/프렌드→실전 전체 대국.
- AP: 기존 A–P 원본 16개 독립 손패 및 기존 16기루 공격(강제 공개 시나리오). 현재 10초 실제 첫 응수 및 이후 공통 경량 경쟁. 전체 바닥 전 계산을 시도했으나 B 19409727에서 CPU-active nested rollouts가 수분 이상 이어져 중단; 온전한 A 대국 1쌍과 B 일부는 별도 `timed` 원자료에 남겼다. 전체 재현은 `bounded`: 낙찰 공약 그대로 바닥을 받은 후 실제 실전 시간제한 준비, 경량 카드 플레이. 바닥 전 공약 변경은 생략되므로 이전 전체 대국 수익과 직접 섞지 않는다.
- NAT: 당시 자연 15NT로 확인된 신규 8개 손패의 원래 첫 재배분(/0). 현재 시작 입찰은 재검사하지 않고 역사적으로 확인된 15NT로 고정; 다섯 좌석의 실제 경량 경쟁 및 내 현재 10초 첫 응수, 이후 같은 bounded 준비/정산. 따라서 자연 입찰 빈도 또는 바닥 전 변화의 독립 평가가 아니라 역사적 자연 진입 조건부 표본이다.
- LOSS: 과거 독립 32손패 fixed-attack 표본 중 R2가 노프렌드로 음수 정산된 유일한 archive seed 98176418/0 (공개 16C 공격; 두 동일 후속 경쟁 환경은 중복 제거). 친구 후보 부족으로 인한 손실인지는 현재 준비에서 확인하며 단순 손실을 모두 엔진 오류로 취급하지 않는다.
- NEW: 신규 최초 10장 32개(대표와 별개), 각 고정 바닥 3장과 새로운 상대 배분 2개. seed 370000000부터 덱 셔플 후 SA/조커 포함 13장 생성 및 10장/바닥 셔플. 두 옵션 중 하나가 구조적으로 생성되는 13장만 선정(정산 결과로 걸러내지 않음); 최초 10장 중복 방지. 16NT 낙찰 고정, 공개 15NT→16C→16NT 표준 시나리오, 바닥 전 변경 생략. 연구용 고정 표본/clock `PreparedRoundEvaluator.withResearchClock(()->0L)`, `chooseSampledConfirmed` 실제 후보 비교 및 `applyPreparation`, 경량 플레이. 이 표본은 신규 옵션이 후보를 생성할 가능성이 있는 손패 조건부 표본이며 일반 딜/자연 입찰 발생률이 아니다. 반복 배분을 각 개별 최초 손패의 독립 관측으로 세지 않는다.
- NEW 최선/최악 2개 배분에 시간제한 준비(quick play)와 live play 진입점을 별도 실험한다. 결과로 선정된 반례이며 평균 우위 근거로 해석하지 않는다.
- A–D의 S06/D04 플래그는 후보 생성/준비만의 변화이며 플레이에선 A로 초기화. E의 B08은 focal auction/preparation에 한정된다. 상대에게 실험 후보가 누출되지 않게 한다. worker 종료 확인 후 다음 옵션 전환. 모든 정책을 다시 실행하고 실제 타임아웃/미완료 표본을 기록한다. 여러 연구 작업이 동시에 실행되므로 wallclock은 단독 머신 benchmark가 아니며 시간 제한 효과와 전략 효과는 분리해 해석한다.

## 98412978 실제 전 단계 사례

| 정책 | 첫 응수 | 최종 역할 | 최종 결과 | 실제 칩 |
|---|---|---|---|---:|
| A | 16NT | 주공 | 16NT 노프렌드 8점 | -128 |
| B | 16NT | 주공 | 16NT ♦K 지정프 17점 | +28 |
| C | 16NT | 주공 | 16NT 노프렌드 8점 | -128 |
| D | 16NT | 주공 | 16NT ♦K 지정프 17점 | +28 |
| E | PASS | 프렌드 | 상대 16C 17점 성공 | +7 |

B08-R2 최초 판단을 바꾸지 않고도 S06-R 경로로 +156칩 회복; E와의 +21은 해당 한 배분의 조건부 차이일 뿐이다. 앞선 S06-R 128배분 결과 및 강한 노프렌드 보존 자료와 별도. 정확한 구별은 입찰 스스로의 손익이 아니라 주공을 맡았을 때 누락 후보의 가치이다.

## 신규 독립 고정표본 32손패 ×2 (64 완전 대응)

| 정책 | 평균 | 성공/백런 | 최악/하위5% 평균 | solo | S06/D04 생성 | 신규 route 채택 | 준비 중앙/P95(ms) |
|---|---:|---|---|---|---|---:|---:|
| A | +7.1875 | 28/1 | -60/-43 | 2 | 0/0 |0|357/2638|
| B | +7.1875 | 28/1 | -60/-43 | 2 | 18/0 |0|606/3392|
| C | +8.09375 | 28/1 | -60/-43 | 2 | 0/46 |6|774/3386|
| D | +8.09375 | 28/1 | -60/-43 | 2 | 18/46 |6|801/3559|
| E | +8.09375 | 28/1 | -60/-43 | 2 | 18/46 |6|783/3273|

D-A 대응 +0.90625칩, 초기 손패 군집 95% 근사 CI [-2.472,+4.284], 10/64 선택 변경(그 중 동일 입찰 준비 차이 8/64), 변경 표본 +5.8칩. B는 신규 후보 생성에도 이 표본에서 자율 채택 차이 없었다. 두 baseline solo 모두 보존. E도 강제 16NT 표본에서는 D와 같으며 B08 입찰 효과로 해석하지 않는다. 고정 clock에서 관측한 시간은 기본 실전 budget 자체가 아니다. D04-R2 이득은 N16 seed370000077/1 +52와 /0 +44 등에 집중; N15 370000074/0 -40과 /1 -10, N29 370000127/0 -22도 존재. 후보 추가가 곧 일률적으로 개선을 보장하지 않는다.

## 바닥 전 무제한 비용 발견

AP B의 own replay Java thread dump (확인 175–190초 실행 중)에서 실제 `RoundPreparation.beforeKitty → PreparationPlanner.beforeKittyContract → BidExpectedScoreEvaluator.expectedConfirmedScore → scorePreparedBid → strategic play → HonorGambleTrial` 계층을 관측했다. 10초 첫 입찰 제한과 구별해야 하는 준비 비용이다. 이번 작업에서 엔진은 변경하지 않았다. 전체 before-kitty를 건너뛴 bounded replay는 평가 한계를 숨기지 않기 위한 별도 진단이다.

## 재현

```powershell
$dir='docs/testing/fifteen-fight/p35-b08-data'
javac -encoding UTF-8 -cp engine/build/classes/java/main -d outputs/p35b08 docs/testing/fifteen-fight/B08R2Pilot.java "$dir/P35Plan.java" "$dir/P35Replay.java"
$cp='outputs/p35b08;engine/build/classes/java/main'
java -Dmighty.verification.fixedDiscardSample=true -cp $cp mighty.ai.bidding.P35Replay NEW fixed 0 64
java -cp $cp mighty.ai.bidding.P35Replay ARCH live 0 1
java -cp $cp mighty.ai.bidding.P35Replay AP bounded 0 16
java -cp $cp mighty.ai.bidding.P35Replay NAT bounded 0 8 "$dir/natural-input.tsv"
java -cp $cp mighty.ai.bidding.P35Replay LOSS bounded 0 1 "$dir/loss-input.tsv"
java -cp $cp mighty.ai.bidding.P35Replay NEW timed 30 31
java -cp $cp mighty.ai.bidding.P35Replay NEW timed 33 34
java -cp $cp mighty.ai.bidding.P35Replay NEW live 30 31
java -cp $cp mighty.ai.bidding.P35Replay NEW live 33 34
node "$dir/SummarizeP35.mjs" outputs/p35b08
```

각 출력을 개별 .tsv로 저장하고 완전한 A–E 대응만 요약에 포함한다. `review.md`는 실제 경로별 상하 반례, `extremes.json`은 전체 구조화 기록이다. 실제 초기 패 선택은 드러낼 필요가 없는 상대 패로 오염되지 않는다. 시간제한 준비 경로는 diagnostic sampled candidate count를 기록했으며(실전 inventory와 반드시 동치 아님), fixed에서 선택 reason을 직접 기록한다. timed의 신규 후보 채택은 실제 프렌드/버림/초구 차이로 해석하고 route reason이 없는 경우 강제로 분류하지 않는다.


## 역사적 및 시간제한 결과 (완료된 전체 대응)

| 셋 | 손패/배분 | A | B | C | D | E | D−A 손패 군집 95% CI |
|---|---:|---:|---:|---:|---:|---:|---:|
| AP bounded |16/16|+7.0625|+8.5625|+7.5625|+6.8125|+5.6875|−0.25 [−3.790,+3.290]|
| NAT bounded |8/8|+13.25|+21.25|−2.75|+21.25|+4.75|+8 [−39.063,+55.063]|
| LOSS bounded |1/1|−96|−96|−96|−96|−4|N/A|
| NAT bounded-fixed first two |2/2|+16|+16|+16|+16|+16|0 [0,0]|
| NEW selected timed quick |2/2|+6|+6|+6|+6|+6|0 [0,0]|
| NEW selected live |2/2|+6|+6|+6|+6|+6|0 [0,0]|

AP 최초 응수 A–D는 동일(13×16NT, 1×17D, 1×17C, 1×PASS). 과거 A–P 사용자 검수 기대값과 15/16 일치; H는 모든 A–D가 17C 선택, 기대 PASS(새 옵션 이전 baseline에서도 발생한다). E 4/16, E의 첫 응수 3건 hard limit; A–D 0건. 역할 A–D 각각 주공 15·프렌드 1; E 주공 5·프렌드 11. D−A 준비 변경 4/16(변경 표본 −1칩), 주공 성공 6→5, backrun 1→1; 최저/하위5% −30 유지. E−D −1.125 [−10.547,+8.297], 최초 응수 변화 11/16, changed-delta −1.636. AP 비교의 before-kitty는 생략된 조건부 진단으로 해석해야 한다. 전체 prekitty A 한 대응은 A +18, B/C/D/E +52였지만 동일 후보가 없거나 준비 timeout 차이였으므로 식별되지 않은 계산 변동으로 분리한다.

NAT A–D 최초 응수 동일; 역할 각각 주공 6·프렌드 2, E 주공 4·프렌드 4. A→D 성공 4→5, 백런 0→0, solo 2→0, 최저/하위5% −128→−8. 그러나 baseline solo 2건은 서로 다르다. 98412978은 실제 S06-R 경로가 생겨 −128→+28 (+156). 반면 98411698은 +128 solo에서 B/D +36 FIRST (−92), D04 경로의 변화 98410195 +32→−4, 둘 다 현재 공약의 sampled inventory에는 신규 경로가 없는 손패다. 동일 첫 두 손패를 바닥 전 생략·고정 clock으로 재평가한 결과 A–E 모두 평균 +16, 각 대응 완전 동일. 따라서 NAT 시간제한 차이를 실제 새 후보 우열로 단정하면 안 된다. 현재 6~10초 입찰 제한을 변경하지 않았으며, 준비 선별/실전 확증 timeout 경계에서 전략 차이와 계산 차이를 분리하는 추가 연구가 필요하다. E−D −16.5 [−29.648,−3.352]는 8개 조건부 사례의 결과이지 일반 입찰 모집단의 확정 효과가 아니다.

LOSS 98176418은 ♠A7, ♦AK34, ♥Q4, ♣2, Joker / 바닥 ♦57 ♠5의 현재 A–D 16NT solo −96 동일, 신규 옵션 경로 0: 현재 S06-R/D04-R2의 조건으로는 누락 가능성이 해결되지 않는다. E 패스 후 16C 프렌드 −4. 미래 연구의 별도 반례로 남김. 기존 원칙을 이유 없이 확대하거나 해당 시드 조건으로 고치지 않았다.

NEW 고정 비교의 큰 개선 N16/1(+52)과 악화 N15/0(−40)을 실제 제한 준비와 경량 플레이, 제한 준비와 실전 플레이로 재검증했다. 두 경우 네/다섯 정책 모두 동일 운영과 결과(+32, −20; 평균 +6). 고정 표본의 이득/손실은 제한 시간에서 재현되지 않았다. 표본 자체 극단 선정이므로 일반 성능 연구가 아니다.

정산 원자료에서 10구 이전 setting 종료를 실제 종료로 보존했다. 초기 하네스의 일부 live 행 `buried`는 플레이되지 않은 잔여카드까지 포함(4장 표기). 이후 연구 하네스는 실제 시작 `DeclarerInfo.discardedCards()`를 직접 기록하도록 고쳤으며 `new-live-corrected-gain.tsv`에 N16/1 재실행 확인(다섯 정책 +32, 실제 묻기 CK D4 S7). 초기 ARCH B/D의 실제 묻기는 앞선 S06-R 정확한 준비 로그 CQ H5 H6, 추가로 표기된 D6는 setting 종료 시 남은 카드다. 초기 기록을 몰래 바꾸지 않으며 corrected replay는 통계의 독립 표본으로 중복 산입하지 않는다. 실제 full history는 종료 시점까지이다.

## 권고

- S06-R: 후보 누락 복구 원리는 지지되며 대표 실제 전 단계에서 +156, 앞선 독립 재배분 128판에서 큰 개선. 그러나 새 최초 손패 32개에서 추가 경로 자율 채택이 없었고 시간제한 도중 기존 경로 복귀 및 98176418 미해결이 있으므로 이번까지 기본 OFF 유지 권고, 실제 시간 최적화·독립 자연 입찰 추가 검증.
- D04-R2: 독립 고정 조건의 +0.906은 CI 0 포함, 백런/최악 손실 증가 없음. 큰 표본 변화가 실제 시간제한 반례에서 소실. 기본 OFF 유지 권고.
- B08-R2: 기존 사용자 채택 ON 유지 권고; 새 옵션 A–D 최초 판단은 변하지 않음. H 불일치는 기존 판단 차이로 별도 절차에서 검토하고 이번에 입찰 원칙 변경하지 않는다.
- 후보와 경로는 단순 키나 특정 손패 결과로 강제하지 않는다. 전체 actual prekitty 비교가 미완료인 만큼 3.5차 연구 단계의 확정적 채택 근거는 제한된다.

원자료: `replay-raw.zip` (개별 TSV와 stderr; 준비/입찰/실제 트릭 기록). `summary.json` 전체 지표, `AP-fidelity.csv` 80 실제 응답/기대/시간, `review.md` 상하 반례, `extremes.json` 기계판독 가능한 전체 선택 자료, `blind.md` 정산 숨긴 사용자 검수 질문. full suite/원격 push/실행기/4차 없음.
