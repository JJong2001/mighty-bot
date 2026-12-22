# S06 — 실제 칩 회수율과 노프렌드 비교 (연구 전용)

기준 엔진: `081fbbb`, 이후 D04-R/D19-R은 문서·실험 자료만 변경. 실전 기본값 및 제한 시간 유지. 16노 낙찰 후 바닥을 받은 시점의 고정 운영 비교이며 자연 입찰 빈도를 주장하지 않는다.

## 1. 정산 경로 감사

- `RoundSettlement.nominal`: 성공 시 기본단위 = 득점−공약+2×(공약−13), 실패 시 부족점수(10점 이상 부족=−15). 노기루 ×2, **선언된** 노프렌드 ×2, 20공약 ×2. 주공은 프렌드 있을 때 2단위, 없을 때 4단위. 프렌드 1단위, 야당 각 −1단위. 팀 실제 프렌드 미확정과 선언 노프렌드를 구분한다. 예고런의 별도 일반 19공약 가산은 이 클래스에 없다: 20공약을 기준으로 배율 적용.
- `RoundSettlement.collect`: 주공만 무한책임, 다른 좌석은 잔고까지 지급. `settle`: 여당 수령액 부족이면 수집 칩을 2:1(3의 배수로 먼저 배분)로 지급, 남은 칩은 잔고 낮은 수령자 우선, 동일 잔고는 난수. 야당 수령은 명목 비율에 따라 배분하고 동일 잔여 처리. 포트(딜미스)는 성공 시 주공 전액(노프) 또는 프렌드 floor(2/5), 최대5칩과 나머지 주공; 실패 시 게임 종료가 아니면 이월, 종료 시 야당 분배. 선언된 주공 손실은 잔고보다 클 수 있다. `ChipEvaluation.survivingTable`이 한 좌석이라도 잔고<=0이면 종료.
- 입찰: `RuleBiddingPolicy`는 작업 스레드에 공개 ledger frame을 복사. `BidExpectedScoreEvaluator`는 가상 좌석을 실제 좌석에 대응한 뒤 `PreparedRoundEvaluator.scorePreparedBid`→`ChipEvaluation.bidScore` 사용. `ContestedSuitAuction`의 재생은 bidScore/score 사용. 선택한 계획을 실제 정산하고 내 좌석의 즉시 정산을 가치로 평가한다. opt-in continuation 프레임에만 추가 장기 가치가 붙으며 `roundOnly`는 그것을 제거한다.
- 바닥 후: `PreparedRoundEvaluator`의 대응 비교·risk confirmation은 `ChipEvaluation.score/projection`을 사용하며 같은 ledger를 virtual seat로 매핑. `PreparationPlanner`의 **사전 구조 추정/후보 축소**는 모든 계획을 정산으로 직접 비교한다는 의미는 아니다(아래 반례). 캐시 키는 `ChipEvaluation.cacheKey`의 공개 잔고/pot/매핑/continuation 및 EvaluationOptions를 포함한다.
- 실제 로컬 시리즈: `engine/strategy/.../ChipSeries`에서 `RoundSettlement.settle`을 한 번 적용하고 총 200칩 보존 및 종료 시 `terminalGains`로 검증. `ChipEvaluation.projection` 역시 동일 `settle`; 같은 난수면 일치한다.
- 유의점: `BotBridge.publicChips`는 balances 미제공 요청에서 frame=null을 허용한다. 그때 score/bidScore는 명목값을 반환하고 종료 여부는 unknown이다. 제공된 balances는 seat/score/pot 검증 후 사용된다. 일부 `HonorGambleTrial.finish`은 여당이면 의도적으로 nominal을 사용하는 **플레이 평가** 경로다. 로컬 `MatchSession`의 practiceScores는 연습/딜미스용이며 원격 게임 서버 정산 원본은 저장소에 없다. 실제 외부 서버와의 지급 내역 대조는 하지 못했다. 본 연구에서는 공개 잔고를 실제로 바인딩했다.
- 실측: 14,636 settlement rows 전부에 대해 `projection`, `score`, `bidScore`, `RoundSettlement.settle`의 선언자 정산 일치; 종료 여부 일치; net 합계+남은 포트=이전 포트 확인. 같은 tie 난수(frame.draw) 사용. 수령 손실은 주공 positive nominal과 positive ordinary 실제 수령의 차이, 비율은 성공 양수청구 총액 대비 ordinary 수령 총액(포트 제외)으로 집계.

## 2. 동일 배분 고정 운영 비교

대표 주공 보유 10장 SA D2 HA CA CK CQ CJ CT C9 JK, 바닥 D3 D4 S2(합법 연구용 합성). 최초 16NT 낙찰. 16/17/18NT solo, 20C→20NT DA/FIRST 지정, 추가로 20NT solo(법적으로 가능) 모두 바닥 3장 유지, D2 초구 계획만 지정하고 이후 실전/경량 자율 플레이. 20C→20NT는 DISCARD에서 실제 두 번 reviseContract를 호출했다. AUTO만 독립적으로 버림·공약·프렌드·초구 결정하며 이미 정해진 실제 비공개 배분은 전달하지 않는다. 준비 단계에서 입력은 own13/public auction/ledger만. 128 fresh seeds 306060000..127, live는 사전 고정 앞8개. 원자료에는 실제 수순 전부. 대표 한 손패의 조건부 배분 신뢰구간이며 여러 최초 손패를 대표하지 않는다.

전원 40칩, pot=0, 경량 128배분:

| 운영 | 명목 EV | 실제 EV | 수령 손실 | 회수율 | 성공 | 백런 | 최소 | 하위5% | 종료 |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 16NT solo D2 | 117.25 | 117.25 | 0 | 100% | 128 | 0 | 96 | 96 | 0 |
| 17NT solo D2 | 108.75 | 108.75 | 0 | 100% | 104 | 0 | -16 | -16 | 9 |
| 18NT solo D2 | 44.25 | 43.125 | 1.125 | 98% | 45 | 0 | -32 | -32 | 45 |
| 20C→20NT DA D2 | 112 | 80 | 32 | 71.43% | 128 | 0 | 80 | 80 | 128 |
| 20C→20NT FIRST D2 | 112 | 80 | 32 | 71.43% | 128 | 0 | 80 | 80 | 128 |
| 20NT solo D2 | -85.75 | -85.75 | 0 | n/a | 0 | 0 | -128 | -128 | 120 |
| AUTO 16NT solo S2 | 129 | 129 | 0 | 100% | 128 | 0 | 96 | 102.86 | 0 |

17 solo−16 solo 대응 Δ−8.50 [−17.38,+0.38], 18−16 Δ−74.125 [−87.34,−60.91], 20DA−16 Δ−37.25 [−39.53,−34.97], AUTO−16 fixed Δ+11.75 [+8.53,+14.97]. 95% normal approximation across allocations, one fixed hand. DA and FIRST actual same because D2's first winner was DA holder on every deal. No general implication of equivalence in other situations.

Live matched 8: 16solo +120 (8/8), 17solo +120 (7/8), 18solo +70 (4/8), 20DA/FIRST +80 (8/8), 20solo −80 (0/8), AUTO +122 (7/8; live prepared 17NT solo S2 rather than quick 16NT). 20DA−16 Δ−40 [−50.27,−29.73]. Preparation itself differs across mode, so actual chips are not solely play divergence. This live sample is small.

## 3. Public chip distribution sensitivity

Same fixed play/trick outcomes rescored across legal 200-chip total tables; pot5 example (35,40,40,40,40 + pot5). Seats are fixed physical seats; opponent-rich and low-seat roles are not given to policy as hidden card knowledge.

| balances D,1,2,3,4 | 16solo | 17solo | 20DA | AUTO | 20DA collection |
|---|---:|---:|---:|---:|---:|
| 40,40,40,40,40 |117.25|108.75|80.00|129.00|71%|
| 38,42,43,37,40 |117.25|108.54|81.02|129.00|72%|
| 40,4,52,52,52 |91.94|84.06|80.25|100.75|72%|
| 40,3,7,75,75 |68.63|61.00|58.27|74.50|52%|
| 40,100,20,20,20 |89.31|73.69|57.81|92.25|52%|
| 4,49,49,49,49 |117.25|108.75|98.00|129.00|88%|
| pot5: 35,40,40,40,40 |122.25|112.81|83.00|134.00|71%|

Additional settlement-only sensitivity: when **actual** friend is the 4-chip seat (other three 52, declarer40), 20DA 104, 92.86% collection. With same public physical table but solo, all 4 opponents pay, so 16solo mean 91.94 on fixed oneLow. This friend-relative table depends on observed outcome and is not a production choice nor a fair paired comparison between differing friend roles. For same physical ledger rank-reversal example 306060006 (equal, both modes): 16solo nominal96>actual96, 20DA nominal112→actual80; higher nominal value becomes lower actual. Twenty quick equal deals show this reversal between those two paths. At 20NT with a friend, per opponent nominal 56, but only 40 can be received, so total 120 gets split 80/40. 16 solo nominal claim is distributed 4 ways; unit 24–36 here, enough to collect in full. Thus no-friend advantage **in these hands/ledgers** is not a scoring artifact, but raising on thinner hands magnifies losses, and the user is correct to distinguish collection from nominal payout.

Separate dynamic evaluation: 8 representative +8 archive fresh allocations quick, first2 of each live, original exact included each mode; six public balance tables (no hidden role-dependent table), current AUTO plus two fixed comparison policies. 396 matched rows align exactly with fixed replay's corresponding mode/plan, points, actual chips and burial. AUTO picks same own preparation across all six ledger patterns (rep quick16NT/S2, live17NT/S2; archive solo). Rep quick fixed8 means +122 equal, +95.50 one-low, +71 two-low; live2 +136 equal, +106 one-low, +78 two-low. This proves that payouts change but does not prove that balances never affect preparation on other hands: this cohort has only two first-hand/kitty compositions.

## 4. Mandatory seed 98412978

Exact archived deck uses shuffle seeds 98412978 and 98412978×21803. Own original SA DA SQ H5 S6 D3 JK H6 H7 CQ; kitty D5 D6 SK; public auction 15NT→rival16C→16NT. Preserved earlier result in `b08r2-validation.md`. Current live AUTO 16NT solo/H5 (buries CQ H6 S6), quick H6 (CQ H5 S6), both 8 points/−128; original record's burial CQ H6 D6 differs and fixed historical plan yields 10/−96 under current play.

User plan: bury CQ and two hearts, keep H5 unless indicated otherwise; FIRST with D3 lead. Since user did not specify which hearts to discard, all 3 possibilities are separate routes. Exact first winner seat1 played DQ and held **no other diamond**, hence returns C2 and declarer expends Joker at second trick. Exact plan scores 11/−20 in both modes for every retained heart. It cannot literally realize diamond return on this deal, but is much less costly than solo. Diagnostic old burial with FIRST/H5 yields 18/+32; don't force the historically better known allocation as a default.

Same original 13 cards, fresh 128 common opponent reallocations 306070000..127, equal balances, quick:

| Route | Actual/nominal | Makes | Backruns | Min | Tail5 | Ends |
|---|---:|---:|---:|---:|---:|---:|
| AUTO solo | -99.875 | 2 | 5 | -240 | -212.57 | 122 |
| historical burial solo | -101.50 | 1 | 1 | -240 | -155.43 | 126 |
| same burial FIRST H5 | +7.5625 | 55 | 0 | -28 | -22.29 | 0 |
| user FIRST D3 keep H5 | +21.3438 | 94 | 0 | -24 | -18.86 | 0 |
| user keep H6 | +21.625 | 95 | 0 | -20 | -18.29 | 0 |
| user keep H7 | +21.9375 | 96 | 0 | -20 | -17.71 | 0 |

User keep H5 minus AUTO +121.219 [112.71,129.73]; live matched8 AUTO−124 (0/8,1backrun,8 ends), user +24 (7/8,0 backrun,0 ends), +148 [109.56,186.44]. Worst and complete histories saved, no hidden data decision. This is strong **conditional evidence** for a missing friend route in this hand, not blanket friend dominance or a global win rate. Public early diamond return actually occurred 58/128 quick, 3/8 live; actual legal diamond return available 109/128,6/8 (offline diagnostic from hands, not policy oracle). Mighty on second trick 3/128 quick,1/8 live; Joker diamond lead later 68/128 and5/8. The user-described full sequence is not forced; subsequent actions are autonomous, so bottleneck in follow-up is separately visible.

**Root cause**: `DiscardPlanExplorer.sampledCandidates` and `explore` both produce only **one** candidate for this precise public preparation, `16NT NONE CONCEDE estimatedLosses=3` (burial differs quick/live). `PreparationPlanner` then has no same-contract friend alternative to compare; time and actual-vs-nominal are not the cause. Current generic FIRST_TRICK generation requires `line.developable()` or a weak-main blocker condition; DA653 is not a one–three round promotion from existing top run with static `DiscardLine` rule, despite a viable handoff/special-assisted return path. Candidate audit in trace.txt records generated/selected lists. Further research should add finite independent friend/recovery candidates under the normal complete-plan data model and compare actual settlement rather than veto all solo, increase arbitrary threshold, or force D3 on specific seed. No production fix in this research phase.

## 5. Reproduction and validation

- `S06Replay.java` under s06-data. Compile using current engine classes: `javac -encoding UTF-8 -cp engine/build/classes/java/main -d outputs/s06 docs/testing/fifteen-fight/s06-data/S06Replay.java`
- Java package `mighty.ai.preparation.S06Replay`, classpath `outputs/s06;engine/build/classes/java/main`. args `128 quick fixed all`, `8 live fixed all`, `8 quick dynamic all`, `2 live dynamic all`, `0 live fixed trace`. Save mode-specific TSV under outputs/s06. `SummarizeS06.ps1` creates summaries and full settlement rows; `ReturnS06.ps1` creates user-return.csv. Raw ZIP includes 4 replay TSV (complete trick histories), full ledger rows, trace, test log; tables available outside ZIP.
- 19 selected tests passed (ActualChipSettlement 8, ChipProjection 3, RoundResult 4, FullNoTrumpHandoff 4); bridge policyParity and decisionStatusCheck passed. No full regression, no build/push. 
- Final recommendation: **existing no-friend economic evaluation maintained, new candidate-generation repair needed** for weak but recoverable paths; no change to defaults from S06. Distinct strategies may have expected gains even where one individual deal loses; retain strongly supported solo routes while pricing legitimate alternatives on common allocations. Report before any phase4.
