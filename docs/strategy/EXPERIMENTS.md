# 실험 기록과 미해결 문제

아래 수치는 사용자와 개발자의 기존 대화 및 당시 실험 보고에서 요약했다. 문서 작성 시 대국을 다시 돌리지는 않았다. 시드와 코드 기준이 달라진 실험을 같은 모집단처럼 합치지 않는다. 원본 로그가 저장소에 있다는 보장은 없다.

## 실험적 전략 · 15노 방어

### 평가 주체를 바로잡은 경위

상대가 봇의 15노를 노리고 부족한 패로 16기루를 부르는 상황이다. **평가 대상은 15노를 먼저 부른 봇**이다. 16 공격자의 손익과 15노 선언자의 손익은 5인 게임에서 서로 반대가 아닐 수 있다.

| 당시 측정 | 관측 | 해석 한계 |
|---|---|---|
| K탑 5장 이상, 기존 패스 18개 | 공격자 입장에서 16 강제 시 평균 +2.78칩 | 방어 효과를 측정하지 않았다. |
| 별도 18개 | 같은 공격자 기준 −1.78칩 | 첫 표본과 방향이 달랐다. |
| 두 표본의 직접 낙찰 | 각각 10/10, 6/6에서 15노 선언자가 프렌드 | 이 표본의 관측이다. 상대가 항상 내 친구가 된다고 처리하지 않는다. |
| 15노 선언자에게 차례가 돌아온 33개 | 첫 수정에서 기존 대비 −28칩 | 마이티 단독이 16노에서 패스로 바뀐 두 판이 합계 −38칩이었다. |

### 마이티 단독 복원 후

| 보유 | 기존 재입찰 | 변경 후 | 기존 기록 기준 차이 합계 |
|---|---|---|---|
| 마이티 단독 | 7/11 | 7/11 | 0칩 |
| 조커 단독 | 4/4 | 4/4 | −12칩 |
| 두 장 보유 | 6/18 | 10/18 | +22칩 |

선택을 다시 확인하고 기존 정산을 재사용한 합계는 +10칩이다. 사후 조정에 사용한 표본이므로 배포 효과의 독립 검증으로 인용하지 않는다. 조커 단독은 패스에서 재입찰로 바뀐 사례가 없다. 이 유형의 신규 재입찰을 별도 수집해야 한다.

## 미해결 · 우선 재현할 두 문제

### 1. 16노 낙찰 후 바닥 전 17♥ 전환

시드 `17505829`. 0번 손패 ♠7·8 / ♥A·K·Q·10·9·7 / ♣4 / 조커. 0번 15노 → 1번 16♦ → 2·3·4번 패스. 실제 바닥은 ♠J·♥6·♠Q로 기록됐다. 이 바닥은 입찰 당시 알 수 없다.

- 실전 비교용 6개 가상 배패에서 0번 평균은 패스 −0.67, 16노 +3.33, 17♥ +15.00칩이었다. 16노 경로에 17♥ 전환 기록이 없었다.
- 원래 16노 경로의 최종 공약 20♥는 +56칩, 변경한 17♥ 경로의 최종 공약 17노는 +44칩이었다. 양쪽 모두 여당 20점이었다.
- 조사할 때는 경로별 낙찰자를 먼저 확인한다. 내가 16노로 낙찰받은 경우에만 바닥 전 17♥ 전환의 생성, 선별, 선택과 실제 실행을 추적한다. 직접 17♥ 선언과 비교할 때 상대 응수 변화도 분리한다. 전환이 없었다는 사실만으로 버그를 확정하지 않는다.

### 2. 15♦ 낙찰 후 실전 20♦와 재현 17노 불일치

바닥 포함 ♠7·K / ♦3·5·7·9·A / ♣2·7·J·Q·K / 조커. **제보는 20♦**였다. 당시 엔진에서 전원 40칩, 팟 0, 나머지 전원 패스를 가정한 브리지 버림 요청은 5개 좌석 모두 17노 전환을 계획했다. 별도 엔진 재현은 ♣2·♦3·♠7 버림, 마이티 프렌드, ♣K 초구였다.

최초 10장과 바닥의 구분, 바닥 전후 변경 시점, 이전 입찰, 잔고와 팟, 실행 중인 엔진 해시가 미확인이다. 서로 다른 입력일 수 있다. 20♦ 선택 원인을 확정하거나 이 패만 차단하지 않는다. 15♦ 유지와 17노 수행의 비교도 별도 과제다.

## 과거 검증의 교훈

- **최종 공약 비교** — `c4b3f9e`에서 시작 ♠2·3·8·9·K / ♦2·5·8·J / ♣9, 바닥 ♥4·♦7·♦A. 256개 동일 배분에서 15♦ 유지가 17♠보다 주공 평균 6.05칩 우위였다. 당시 내부 점수는 높은 공약을 과대평가했다. 현 버전에 같은 결과가 나오는지는 재검증한다.
- **입찰 추정 오차** — `731094`에서 16♠와 패스의 차이는 처음 3개 배패 +7.33칩, 6개 −1.17칩이었다. 당시 명목 정산 실험이다. `1198114`에서는 같은 6개 배패도 즉시 낙찰 가정과 실제 후속 입찰에서 순위가 바뀌었다.
- **거짓 입찰** — 약한 15로 진입, 가능한 다른 문양을 숨긴 15, 강한 패로 낮게 시작하는 행동을 구분한다. 상대 정책을 고정하고 혼합률만 재가중하면 직접 손익만 보인다. 상대가 빈도를 알고 대응을 바꾸는 균형 효과는 미측정이다.
- **잔고와 종료** — 동일 플레이의 100칩과 10칩 자리 맞교환에서 100칩이 평균 0.81칩 덜 벌었다. 이는 정산 구조의 효과다. 56칩부터 지금 수익을 양보해 게임을 끝내야 한다는 증거는 없다. `998007` 한 판의 풀노를 사후 17노로 바꾸면 8게임 평균이 +6.25에서 −3.00칩으로 뒤집혔다. −3칩을 종료 보너스로 쓰지 않는다.
- **종료 연구 보류** — 본인이 주공으로 성공하거나 프렌드로 정상적으로 지원해 성공하는 종료와 단순 게임 종료를 구별한다. 프렌드가 일부러 주공을 실패시키는 정책은 연구 대상에서 제외한다. 현재 사용자 방침은 이번 판 실제 칩 계산을 유지하는 것이다.

## O04: 노기루 야당 문양 분담

| ID | JVM 설정 | 기본값 | 범위 | 결과 |
|---|---|---|---|---|
| O04 | `mighty.experimental.oppositionSuitSharing` | OFF | 실전 및 공약 시험의 노기루 야당 버림 | D05 기존 배분에서는 저지 개선, 독립 신규 80판에서는 저지 건수 변화 없음. [상세](../testing/fifteen-fight/o04-suit-sharing.md). |

## O05: 노기루 야당 잔여 문양 수비 기회

| ID | JVM 설정 | 기본값 | 결과 |
|---|---|---|---|
| O05-C | `mighty.experimental.oppositionDefenseDeadline` | OFF | O04의 수비 손실 비교에서 특수 소모 기한과 남는 일반 회전을 확인한다. |
| O05-D | `mighty.experimental.oppositionResidualSuit` | OFF | O04의 수비 손실 비교에서 공개 보유 범위와 실제 진행 근거를 분리한다. |

두 옵션은 O04가 켜져야 동작한다. 신규 풀노 128쌍에서 O04의 우위나 O05의 추가 향상이 확인되지 않았다. [연구와 원자료](../testing/fifteen-fight/o05-defense-opportunity.md).

## D06: 일반 A 프렌드 진입·반환

| ID | JVM 설정 | 기본값 | 적용 범위 |
|---|---|---|---|
| D06 | `mighty.experimental.friendEntryPlanning` | OFF | 노기루의 동일 공약 준비와 실제 첫 두 선출. [D06 검증](../testing/fifteen-fight/d06-friend-entry-planning.md). |


## E02: 공약 및 운영 계획 통합 평가

| 플래그 | 기본값 | 범위 |
|---|---|---|
| `mighty.experimental.jointContractPlanning` | OFF | 5인·공개 잔고·바닥 확인 뒤 공약/버림/프렌드/초구 비교. 입찰용 중첩 없음. [E02 검증](../testing/fifteen-fight/e02-joint-contract-planning.md) |


## E03: 준비 평가 결과 재사용

새 실전 전략 스위치 없음. E02가 켜진 같은 준비 요청 내부의 완결된 경량 재생만 재사용하고, E02는 계속 기본 OFF다. E02 구현과 비교하려면 검증 JVM에서 `mighty.verification.originalPreparationBank=true`, `mighty.verification.disablePreparationReuse=true`, `mighty.verification.disablePreparationDedup=true`를 함께 준다. [정확도·성능 자료](../testing/fifteen-fight/e03-preparation-replay.md).


## E04: 운영 버림 보존과 준비 시계 실험

E02가 이미 ON인 개인판의 5인 준비에서만 적용한다. 세 옵션 모두 기본 OFF. 실전 시계, 위험 승인 하한, 기존 입찰 경로 변경 없음. [E04 비교 자료](../testing/fifteen-fight/e04-burial-and-budget.md).

| 옵션 | 범위 |
|---|---|
| `mighty.experimental.preserveOperationalBurials` | 주력과 호출을 지키는 의미 있는 사이드 버림 한 쌍을 E02에 추가 |
| `mighty.experimental.cacheCompletedRiskProofs` | 같은 실행 조건과 같은 기준 운영으로 끝난 위험 증명만 요청 내부에서 재사용 |
| `mighty.experimental.sharedPreparationDeadline` | 기존 준비 시계의 일부를 공동 확증에 예약; 불완전한 위험 증명으로 상향하지 않음 |

## D07: 조커 사용 기한 및 자원 관리

| ID | JVM 설정 | 기본값 | 범위 |
|---|---|---|---|
| D07-A | `mighty.experimental.declarerJokerManagement` | OFF | 안전한 일반 회수와 조커의 후속 가치, 9·10구 쌍 비교 |
| D07-B | `mighty.experimental.friendJokerManagement` | OFF | 확정 주공 승구 보존 및 공약 확정 가능한 마지막 조커 |
| D07-C | `mighty.experimental.oppositionJokerManagement` | OFF | 9구 점수 투입과 조커 캡처의 실패선·마지막 구 비교 |

실전과 경량 플레이 모두 같은 조건에서 작동한다. 기존 `trialJokerRecovery`를 제거하거나 활성화하지 않는다. [D07 감사와 재생 자료](../testing/fifteen-fight/d07-joker-management.md).

## D08: 마이티 선 회수와 통합 교차 검증

D08은 신규 전략 옵션을 추가하지 않는다. 별도의 연구용 조합에서 기존 실험들을 켜고 검증하며, 전역 평가 캐시를 설정별로 분리한다. [D08 현황과 대응 자료](../testing/fifteen-fight/d08-mighty-audit.md).

## B08-R 및 D09: 재입찰 경로, 초구와 반환 신호

| ID | JVM 옵션 | 기본값 | 적용 범위 |
|---|---|---|---|
| B08-R | `mighty.experimental.noTrumpRebidRevised` | OFF | 내가 15노를 먼저 부른 뒤 상대가 16기루로 높인 경쟁. 유지·바닥 전 전환·직접 선점을 구별하며 기존 B08을 보존 |
| D09 주공 | `mighty.experimental.noTrumpOpeningHonorSignal` | OFF | 노기루 초구에서 조커프에 연속 탑의 하단을, 마이티프에 확정 승구를 전달하려는 후보 |
| D09 프렌드 | `mighty.experimental.noTrumpJokerReturnSignal` | OFF | 노기루 조커프의 반환 신호 해석. 실제로 낼 수 있는 반환 문양과 이후 소진 여부를 우선 확인 |

B08-R의 자격은 후보 생성의 근거이지 채택 보증이 아니다. 바닥 전 비교에는 가상 공통 배분만 사용한다. 상대의 높은 입찰을 통해 일반 K 프렌드를 검토하더라도 실제 보유자 추정을 확정하지 않는다. D09의 초구 신호도 공개 정보의 가설이지 숨은 카드 보유에 대한 증명이 아니다.

재현 도구와 코호트는 [fifteen-fight](../testing/fifteen-fight/)의 B08RReplay, B08RSummary, D09Replay에 보존한다. 실행기 기본값이나 일반 실전 시간 한도를 바꾸지 않는다.
## 1차 L·N 운영 개선: D08-R / D13 / D14

| ID | JVM 옵션 | 기본값 | 독립 검증 범위 |
|---|---|---|---|
| D08-R | `mighty.experimental.declarerMightyRotation` | OFF | 마이티 회수와 메인 A 보존. 조커가 있고 같은 메인이 반환되는 제한 조건. [D08-R-M01](../testing/fifteen-fight/d08r-mighty-rotation.md) |
| D13 | `mighty.experimental.noTrumpDeficitHonorFriend` | OFF | 장악을 보완하는 결손 상위 프렌드·버림·초구·진입을 공통 배분으로 비교 |
| D14-A | `mighty.experimental.friendOrderedFullReturn` | OFF | 실제 선 인계 뒤 합법·가용한 20문양 우선순위를 적용. [D14-S01](../testing/fifteen-fight/d14-ordered-receiver.md) |
| D14-B | `mighty.experimental.declarerOrderedFullReturn` | OFF | 이미 결정한 20노 운영의 주 반환과 독립 회수 문양을 실제 공약 이력으로 송신 |

지정 카드가 주공 수중에 있는 것처럼 승구로 계산하지 않는다. 수신·송신을 독립적으로 비교하며, 기존 수신기는 신호의 마지막 문양을 우선할 수 있으므로 송신 단독으로 뜻이 통한다고 가정하지 않는다. 준비를 고정한 원본과 자율 준비, 경량과 실전, 10초와 60초 연구 결과는 분리한다. 이 실험으로 공약 상승 문턱, 입찰 시간, 위험 확인, 실행기 설정을 변경하지 않는다.


## D15: 프렌드 확정 승구 양보

| ID | JVM 옵션 | 기본값 | 적용 범위 |
|---|---|---|---|
| D15 | `mighty.experimental.declarerFriendWinnerYield` | OFF | 노기루 주공의 현재 프렌드 승구가 공개 정보로 확정될 때 실전·경량 공통으로 합법적인 양보를 검토. D08-R과 독립. |

D08·E03 평가 캐시는 전략 옵션 스냅샷으로 분리한다. ♣10이 고정된 배분은 프렌드가 실제로 그렇게 반환할 빈도의 증거가 아니다. [재검증과 채택 권고](../testing/fifteen-fight/d15-integration.md).

## 노기루 주공 2차 실험

D15-R, D08-R2, D16, D17은 각각 기본 OFF. 기존 D15·D08-R 및 다른 기본값은 변경하지 않았다. D15-R은 원래 성공적으로 양보하던 일반 버림을 보존한다. D08-R2는 마이티 회수와 조커 지정의 차이를 실제 남은 상위 카드로 확인한다. D16은 공약 예산을 넘길 수 있는 의도적 양보를 막으며, 즉시 가능한 메인 승격은 보존한다. D17의 장문양 풀노는 20문양→20노 반환 요청을 포함하는 준비 후보일 뿐이며, 기존 위험 확인을 그대로 거친다.

[비교표와 재현 자료](../testing/fifteen-fight/declarer-phase2.md)

## 개인판 운영 개선 1차 (2026-12-23)

| ID | JVM 옵션 | 기본값 | 범위 |
|---|---|---|---|
| D18-R | mighty.experimental.declarerEarlyLossTimingExtended | OFF | 기존 D18의 후반 손패 제한을 완화한 6~10장 조건부 조기 실점 비교. D18 기본 ON은 유지. |
| D20 | mighty.experimental.noTrumpMainFirstMightyCall | OFF | 메인 승구 소진 후 마이티 호출 후보, 실전 및 경량. |
| F11 | mighty.experimental.mightyFriendLateWinnerManagement | OFF | 공개 정보상 확정 탑 보존, 불확실한 점수카드의 후반 실점 예방. |

기존 개인판의 활성 전략, 시간, 입찰/공약 선택 기준 및 실행기는 그대로 유지한다. 신규 세 옵션은 bridge health에 개별 노출되며 평가 옵션 캐시에서 구별된다.
[1차 비교 결과](../testing/fifteen-fight/phase1-d18r-d20-f11.md).
### D20-R (2026-12-23 추가)
- mighty.experimental.noTrumpMainControlMightyCall: 기본 OFF. 외부 메인 일반 카드가 모두 소진된 시점(메인 선소진과 구별), 조커 회수 여력이 있는 경우의 사이드 점수카드 호출. 기존 D20 후반 경로도 포함하며 기존 D20 중복 활성화 불필요. F11과 결합 권고, 옵션 기본값 자체는 변경하지 않음.
- F11은 D20-R ON일 때 공개된 마이티 진입·조커 회수 후 마지막 비점수 보존을 추가. D18-R 기존 적용 범위 유지.
- [최종 1차 운영 연구](../testing/fifteen-fight/d20-r-main-control.md).
### Phase 1 adoption (2026-12-23)
User approved D18-R, D20-R and F11 ON by default. Legacy D20 stays OFF; revised D20-R includes its fallback. Historical trial setting above is superseded. No other strategy or time limit changes. See docs/testing/fifteen-fight/phase1-adoption.md.

### Phase 2 results (2026-12-23)
- B09-06 mighty.experimental.noTrumpOrdinaryRaiseProof: default OFF; ordinary NT same-multiplier raises gain paired risk confirmation, no penalty duplication. Fixed samples showed no autonomous selection gain.
- B09-01-R mighty.experimental.weakNoTrumpRecoveryAlternatives: default OFF; legal minimum suited recovery candidate with visible unresolved main structure, fast unpriced selection excluded. Live candidate admission can fail external replays; research results do not support adoption.
- Phase 1 defaults D18-R/D20-R/F11 remain ON; legacy D20 OFF. User decision pending for any phase-2 changes. See docs/testing/fifteen-fight/phase2-contract-evaluation.md.

### S06-R (Phase 3.5)
- mighty.experimental.noTrumpFriendRecoveryAlternatives: default OFF. Bounded first-trick/named top gapped own-top NT handoff candidates, require paired settlement against legacy fallback. See [S06-R](../testing/fifteen-fight/s06-r-friend-recovery.md). Cold fast preparation can time out, no adoption yet.

### D04-R2 (Phase 3.5)
- mighty.experimental.noTrumpNamedAceAlternatives: default OFF. Bounded direct named-A, side cash then call, and first-trick same-burial alternatives subject to paired settlement. See [D04-R2](../testing/fifteen-fight/d04-r2-direct-named-ace.md). Distinct from existing D04 play switch; timed live sensitivity and independent uncertainty remain.

## 개인판 3.6차 실험 (2e8e40e 기준)

- S06-R 경량 준비에서 노프렌드와 초구프의 대응 검증을 먼저 끝내고 지정프와 비교한다. 같은 8배분과 한도를 쓴다. 완료한 판단의 보존과 처리 시간 단축은 구별한다.
- D04-R2의 8배분 후보 비교는 기루·노기루 간 별도 확증을 대체하지 않는다. 기존 16노가 예선에 포함되더라도 중복 제거로 확증을 잃지 않게 한다.
- 주공이 노기루에서 초구로 연 문양을 친구가 반환할 때 마이티로 회수하고 A를 낸 뒤 외부 상위를 다시 본다. 남은 사이드 물패 회수에 마이티가 필요할 수도 있다. 조건 확대와 기본 채택은 보류한다.
- 세 실험 모두 기본 OFF. [재현 조건과 반례](../testing/fifteen-fight/phase36/README.md)

## 3.6차 후속 실험 · 노기루 주공과 프렌드

주공은 사이드 A를 먼저 쓰고 다른 문양의 A프를 찾았을 때, 돌아온 문양에 마이티로 한 바퀴를 더 돌리고 K를 낸 뒤 외부 상위를 다시 본다. 조커콜 카드를 직접 갖고 조커 회수가 가능한 시점에는 먼저 맞는 수를 검토한다. 프렌드는 주공이 한 번 걷은 사이드 A만 보고 그 문양의 불확실한 점수카드로 반환할 필요가 없다. 주공은 낮은 반환에 마지막 물패를 털어도 허용 실점을 지킬 수 있는지 본다.

적용은 [제한된 조건의 실험](../testing/fifteen-fight/phase36/side-return.md)으로 분리했다. 초구 승구와 명시적 반환 요청, 일반 탑 반환을 구분한다. 개별 행동의 일반적인 칩 우위는 미확정이다.

## 3.6차 후속 개인판 채택

직전 네 가지 운영 옵션 sideAceReturnRecovery, jokerCoveredSingleton, lowSideReturn, shedOnLowReturn을 기본 ON으로 채택했다. 실전·경량 공통이며 각 옵션에 mighty.experimental. 접두어를 붙여 개별 해제할 수 있다. 아래 [추가 검증](../testing/fifteen-fight/phase36/side-return.md)에서 손패를 바꿔도 결합 효과의 방향은 유지됐다. 사용자 운영 재현과 손익을 함께 고려한 결정이며 네 규칙 각각의 수익 우위가 확정된 것은 아니다. 선행 준비 실험 및 일반 returnedSuitRecovery 설정은 유지한다.
