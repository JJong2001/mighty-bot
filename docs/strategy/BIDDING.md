# 입찰과 재입찰

## 확립된 전략 · 세 번의 결정

1. **입찰할 때 10장**으로 주력 후보, 수행 상한, 합법적인 최저 높이, 노기루 진입과 패스를 검토한다. 상대에게 낙찰시켰을 때 내 야당 손실과 프렌드 수익까지 비교한다. 16을 할 만하다고 15로 먹을 수 있는 패를 16으로 시작할 이유는 없다.
2. **낙찰 직후 같은 10장**으로 유지와 바닥 전 전환을 비교한다. 입찰에서 이긴 높이와 실제로 운영하고 싶은 공약은 다를 수 있다. 주력이 명확하면 15노 낙찰 후 16기루를 검토한다. 주력이 모호하다면 15노로 바닥을 보고 17기루로 가는 선택권을 남긴다. 잘못된 문양으로 16을 찍으면 바닥 후 다른 문양은 18부터다.
3. **바닥을 받은 13장**으로 주력과 수행 상한을 다시 평가한다. 버림, 프렌드, 초구와 선 회수 계획을 함께 비교한다. 10장에서 탈락한 문양도 바닥으로 새로 살아날 수 있다. 노기루 유지 자격은 [노기루](NO_TRUMP.md)를 따른다.

높은 공약 자체에 임의의 보너스를 주지 않는다. 가벼운 패 평가는 탐색을 줄이는 데 사용한다. 최종 후보는 같은 숨은 배분에 대한 실제 칩으로 비교한다. 성공률만 높여도 더 큰 수익을 놓칠 수 있다.

## 15노를 밟는 상대에게 대응

**내가 15노를 먼저 불렀고 상대가 16기루를 부른 뒤 내 차례가 돌아온 상황**이다. 상대가 약한 16을 이용해 바닥을 얻고 내 특수카드를 프렌드 자원으로 쓰는 것이 우려의 출발점이다.

| 내 자원 | 사용자 원칙 | 확인할 사항 |
|---|---|---|
| 마이티 단독 | 기존 보수적 판단 유지 | 정상적인 16노를 추가 조건으로 패스로 바꾸지 않는다. |
| 조커 단독 | 기존보다 적극적으로 비교 | 16노로 낙찰받고 바닥 전에 17기루로 갈 경로를 포함한다. |
| 마이티와 조커 | 가장 적극적으로 검토 | 실제 공약에서 마이티 문양이 바뀌는지 확인한다. |
| 공통 | 주력 붕괴에 의한 백런 방지 | 사이드에서 계획적으로 맞는 구와 구별한다. |

상대의 정상 16과 공격적인 16을 모두 가능하게 둔다. 상대가 K탑 5장에 한정된다고 가정하지 않는다. 약한 상대를 가상으로 생성하는 로직이 봇 자신의 실전 공격 후보를 늘리지 않도록 한다. 유저별 성향을 관측한 것처럼 가중치를 만들지 않는다.

## 실험적 전략 · 현재 구현의 해석

조커 보유 시 6개 공통 배패가 완주하고 주력 붕괴가 없으면 단독 조커는 가장 유리한 한 쌍의 차이를 빼도 패스보다 나아야 한다. 두 특수카드가 있으면 평균 우위를 본다. 표본이 부족하거나 붕괴가 있으면 더 엄격한 짝차이 검사를 쓴다. 가상 대국에서 주공의 주력 붕괴와 백런이 함께 관측된 후보는 방어 입찰에서 차단한다. 6개는 계산 예산에 따른 선택이며 최적 표본 수로 검증하지 않았다.

- 16노와 17♥를 비교할 때 16노 낙찰 후 17♥로 변경할 수 있는지 확인한다. 직접 17♥의 가치는 상대 재입찰 억제, 공개 정보, 가능한 최종 공약이 달라지는 정도에 달려 있다.
- 15기루의 진짜 문양, 약한 패, 다른 주력을 숨긴 패는 서로 다른 조건이다. 분류된 손패의 비중과 사람이 실제로 거짓을 선택할 조건부 확률을 구별한다.
- 패스 후 내가 강한 프렌드가 되는 경우도 이득일 수 있다. 특정 좌석의 칩만 보고 자동 인상하거나 패스하지 않는다.

관련 코드 — [RuleBiddingPolicy.java](../../engine/src/mighty/ai/bidding/RuleBiddingPolicy.java), [ContestedSuitAuction.java](../../engine/src/mighty/ai/bidding/ContestedSuitAuction.java), [AuctionContinuation.java](../../engine/src/mighty/ai/bidding/AuctionContinuation.java). [검증 기록](EXPERIMENTS.md)도 함께 본다.

## 개인판 5인 첫 입찰과 재입찰 · 2026-12-20

첫 입찰자가 주공을 피하려는 13은 문양 선택보다 낮은 높이가 중요하다. 사용자가 거절한 Q 이하 네 장 일곱 사례를 기준으로 삼았다. Q 다섯 장은 초구가 있어도 경계선이고 K 네 장도 초구가 필요하다. A 네 장이나 Q 네 장에 조커 또는 마이티가 있으면 기존 비교를 유지한다.

- 적용 범위는 10장 중 네 장 이상인 문양이 하나이고, 해당 공약에서 마이티와 조커가 없고, 별도 노기루 평가가 15에 미달하는 경우다.
- 개인판의 잠정 구현은 Q 이하 네 장, 또는 초구 없는 Q 다섯 장과 K 네 장을 첫 자리 13으로 제한한다. Q 다섯 장과 K 네 장에서 사이드 연속 탑 합계가 하나면 14, 둘 이상이면 15로 시작한다. 해당 패로 한 번 입찰한 뒤 상대가 상향하면 패스한다. 상대가 이미 15 이상을 제시해도 경쟁하지 않는다.
- 14와 15의 분기, Q 이하 네 장에 대한 일반화는 실험 가설이다. 다른 사람이 먼저 13이나 14를 부르면 자신의 상한이 14 이하면 패스하고 나머지는 기존 비교를 유지한다. 바닥을 본 뒤 공약 변경과 상대의 입찰 해석은 별도로 유지한다.
- 변경 전 생성 표본에서 초구 있는 Q 다섯 장 32판의 15 시작 정산은 재입찰 허용 시 −68칩, 상대 상향 즉시 패스 시 +21칩이었다. 경량 경매에서 얻은 결과로 실제 대국 수익률이나 변경 후 정산을 의미하지 않는다. 두 장문양, 특수카드 보유, 14와 15의 세부 경계는 추가 검토한다.

### 특수카드와 초구의 우선순위

주공 후보가 바닥을 보기 전, Q 다섯 장에 조커 또는 해당 공약의 마이티가 있으면 사이드 확정 승구가 없어도 15기루 진입을 허용한다. 사이드 탑만 있는 Q 다섯 장은 여전히 경계선이다. 특수카드를 사이드 승구 한 장으로 환산하지 않는다. 마이티는 삽 기루일 때 다리A로 판정한다. 15 진입 자격만으로 16 이상 재입찰을 확정하지 않으며 특수카드 보유 패의 상위 경쟁은 기존 평가를 유지한다.

### Q 이하의 장수 기준

Q 이하에서는 최고 카드보다 기루 장수를 우선한다. 위 Q 다섯 장 기준은 J10을 함께 보유한 경우와 J 또는 10 이하가 최고인 다섯 장에도 동일하게 적용한다. 특수카드가 있으면 15 진입을 허용하고, 초구만 있으면 경계선으로 검토한다. 사이드 승구 수에 따른 14와 15 구분은 잠정 구현이다. 네 장에서 다섯 장으로 늘어나는 차이를 반영하며 여섯 장 이상은 기존 평가를 유지한다.

## Personal K-high four-card entry

Enabled in the personal build. Use `-Dmighty.experimental.splitFifteenEntry=false` to restore
the previous personal opening heuristic. This opening flag does not control responses. It applies only
to a marginal five-player opening with one eligible K-high four-card trump
holding, a side entry, no Mighty or Joker, and no independent competing plan.

- 14 of the suit is the conservative entry (including on an incomplete run),
  rather than asking that sparse sample results first justify raising 13 to 14.
- First, draw paired hypothetical deals, let everyone pass over 15, and keep the
  awarded contract fixed through preparation. The immediate 15 settlement must
  still be positive after dropping its most favorable deal. An opponent's
  overcall cannot help this test.
- Only then compare normal paired first bids of 14 and 15 through standard
  bidding, preparation, play, and immediate chip settlement. Let the rivals
  continue bidding; the marginal opener passes subsequent offers. Paired rival
  stochastic choices share a draw per hand, seat, and decision number. A 15 must
  show a gain without its best pair and pass the existing suit-risk check.
- Retain the previous personal opening by explicitly switching the flag off.
  Validation limits: the rival policy is synthetic, the 12-board screen is
  limited, and even a positive validation is not a claim about a human table.

## Responding to a suited 15

The supplemental suited 16 screen does not infer a trump campaign from an ace
and an entry alone. Require a reachable trump run (already established, or
promoted behind one stopper with a separate recovery) or an established side
run when the bidder has few side cards to dispose of and a special reserved
for recovery. A playable short suit remains eligible. Do not assume a specific
kitty or friend; the paired play trials still determine the choice.

Before publishing a new response to a suited 15, complete the existing minimum
screen of common deals. A supplemental 16 must clear both pass and the best
ordinary route on those same deals, without an observed main-suit collapse
causing a backrun. An interrupted prefix keeps the established action. This
does not change the personal 14/15 opening split or preparation after award.
## B08-R2 개인판 첫 재입찰 실험

내 첫 선언이 15노이고 상대가 16기루로 밟은 5인전에서만 적용한다. 자기 10장과 공개 이력으로 기존 B08-R의 자격 및 선점 판정을 재사용한다. 자격이 있으면 16노, 선점 판정이면 주력 17기루를 합법 후보 안에서 우선한다. 미달이나 범위 밖이면 기존 정책에 맡긴다. 이후 경쟁과 바닥 전환은 별도 판단이다. 상대 성향에 따라 내 정책을 바꾸지 않는다.

기본 OFF인 mighty.experimental.noTrumpRebidPriority로 분리했다. 16개 검토 패의 첫 행동 재현과 새 배분의 경량 정산은 [B08-R2 파일럿](../testing/fifteen-fight/b08r2-pilot.md) 참고. 독립 손패에서의 손실 허용 범위와 후속 경쟁은 미확정이다.

### 개인판 채택 후속
B08-R2 첫 응수 우선 옵션은 사용자 선택으로 개인판에서 기본 ON으로 전환했다. 앞의 OFF는 독립 검증 당시의 상태다. 기존 B08-R/B08은 OFF, 이후 공약 변경·입찰 제한은 보존한다. [실행판과 검증](../testing/fifteen-fight/f01-f02-b08r2-personal-release.md).

### B09-01: 장문양과 실제 승구

노기루에서 막힌 장문양을 평가할 때 사이드에서 사용할 마이티는 주력 제거로 중복 계산하지 않는다. 경쟁 상대의 사이드 입찰만으로 프렌드가 그 문양을 반환하거나 별도 승구를 줄 것으로 보지 않는다. 마이티가 있어야 막힌 주력이 진행되는 조건에서 직접 메인 호출과 사이드 탑 후 메인 호출은 기본이다. 비교용 18기루 보험 후보는 기본 OFF이다. [B09-01 재현과 독립 실칩 비교](../testing/fifteen-fight/b09-01-weak-no-trump.md).
