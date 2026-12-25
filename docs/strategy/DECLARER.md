# 주공 운영

[후속 4차](../testing/four-stage/README.md)에서 노기루 주공 후수의 확정 일반 탑 승리를 평가 대국에도 적용했다. 조커콜이 아니고 세 장 이상 남았으며 같은 문양 탑으로 확실히 이긴다면 조커를 다음 회수에 남긴다. 남은 두 장과 조커콜 대응은 이 교정에서 제외한다.

## 확립된 전략 · 선을 어디서 되찾을지 먼저 정한다

현재 구를 먹는 방법이 여러 개라면 다음 선출과 그 뒤 회수 수단을 그린다. 야당은 주공이 원하는 기루를 돌려줄 유인이 거의 없다. 프렌드의 반환과 현재 돌아가는 문양이 특수카드를 원하는 곳에 사용할 마지막 기회일 수 있다.

### 마이티와 조커의 역할

- 마이티는 따라낼 때 다양한 문양의 선을 회수할 수 있지만 선출하면 자신의 문양을 돌린다. 조커는 선을 잡고 문양을 지정할 수 있다.
- 프렌드가 ♣를 반환하고 야당 ♣K를 내 ♣Q로 이길 수 없다면 마이티로 잡고 조커를 남길 수 있다. 마이티와 조커 모두 ♣Q를 보존한다. 다음에 야당 기루가 남아 있으면 조커로 기루를 지정한다. 핵심은 지금 마이티를 원하는 문양에 쓸 기회다. 3구와 4구라는 번호는 조건이 아니다.
- 반례로 내 ♣K가 이미 탑이고 일반 카드로 안전하게 받을 수 있다면 ♣K로 잡는다. 조커는 다른 주력의 상위를 빼는 데 쓸 수 있다. 동료가 확정적으로 먹는다면 둘 다 남길 수 있다.

### 기루 제거와 부기루 개발

야당의 마지막 기루 한 장을 제거하면 부기루를 위에서부터 내릴 수 있는지 확인한다. 남은 한 장이 프렌드의 기루일 수도 있고, 그 간을 받아야만 공약에 성공한다면 성공 경로를 없애지 않는다. 잔여 기루의 위치별 성공 가능성과 실패 시 추가 손실을 비교한다.

- 기루가 ♦A·9·8·7·5·4이고 프렌드가 기루를 반환했다. ♦A로 회수하면 외부 기루가 끝나는 상황이면 조커를 부기루에 남긴다.
- 기루에서 조커 프렌드를 바로 부르지 않았다면 친구가 반환해 줄 수 있는 부기루에서 찾는 방안을 검토한다. 물패 한 장짜리 문양을 내면 친구가 반환해도 계획에 도움이 안 될 수 있다.
- K·Q·J가 이어지는 문양은 위에서부터 내며 A를 빼는 방법을 검토한다. 낮은 카드부터 던져 상위 여러 장에 따로 맞는 위험과 비교한다.

- 야당의 높은 간이 확정된 구에서, 합법적인 무점수 물패가 있고 그 카드를 버려도 부기루 개발이나 점수 받침을 해치지 않는다면 이기지 못하는 낮은 기루를 남긴다. 문양 추종, 버릴 대안이 없는 경우, 이길 수 있는 역간, 물패 소모가 이후 점수를 노출하는 경우의 비교는 그대로 둔다.

### 성공을 위해 필요한 위험

실패가 거의 확실한 안전한 수와 특정 배분에서만 성공하는 수를 비교한다. 후자는 실패 손실이 조금 커져도 성공 시 실제 칩 이득이 충분하면 선택할 수 있다. 과거의 ‘한 구 더 맞으면 6칩, 성공 전환은 14칩 이상’은 당시 사례의 설명이다. 고정 상수로 쓰지 않는다.

주공이 이길 수 있는 ♥Q 선출에 ♥K·6을 들었다면 뒤에 사람이 많아도 K로 즉시 회수할 기회를 본다. 6을 내고 K가 나중에 A에 잡힐 수도 있다. 맨바닥에 마이티를 쓰는 대안은 마이티만 가능한 후속 역할을 잃는 비용까지 비교한다.

관련 코드 — [RulePlayPolicy.java](../../engine/src/mighty/ai/play/RulePlayPolicy.java), [CardResources.java](../../engine/src/mighty/ai/play/CardResources.java).


### Secure opening and low Joker-friend fallback

With a retained Mighty and an outside Joker in an unchanged suited contract,
keep a secure planned opening. A lead is secure only when no unseen card can
beat it under the opening-trick rules; a side honor exposed to an outside higher
card or a legal ruff does not count. Do not spend Mighty simply because it is held:
if no secure opening is planned or available without spending Mighty, prefer a
legal low non-point side lead with Joker friend. Prefer leads that develop a side
honor; retain Mighty as an entry. Contract and discard are unchanged.
Fast auction trials apply this same deterministic rule after selecting their
own discard candidate; they do not run the optional nested comparison below.

### Experimental promotion opening and friend comparison

Enable with JVM option `-Dmighty.ai.promotionFriend=true` (off by default).
The chosen suited contract and discard stay fixed. Keep the selected fallback opening and
friend as the baseline, and enumerate low side openings with one higher blocker
that can promote at least one point card. Compare both Joker friend and
first-trick friend for each opening, including when the baseline opening was high.

The trial uses the fast rule-play policy and ten paired screening deals, then
32 different paired confirmation deals for both friends on the best alternative opening.
First-trick friend must also beat Joker friend on that opening and complete
the promotion route more often. Joker friend can still beat the original plan
if first-trick friend is rejected. Require a clear paired settlement gain and no
increase in severe failures or early enemy-Joker interruptions that the declarer
cannot recover from within two tricks. The early window is the first six tricks.
The rollout budget is eight seconds (`-Dmighty.ai.promotionFriend.budgetMillis`,
capped at 30); retain the original plan on timeout or inconclusive results.
This does not change bidding or force a trump return in live play.

### Friend trump-return diagnostics

Diagnostic auction runs group settled own-declarer suited samples by contract
and first early friend lead (tricks 2–4). Joker leads use the declared suit.
They distinguish a non-trump lead, a
trump return that did not give declarer the lead, a non-Mighty entry, and a
Mighty entry with or without control of the following trick. The groups record
deal count, contract success, and settlement. This is a post-play trace, not a
bidding adjustment; actual hidden cards are not added to the policy inputs.

### Confirmation for exposed contract upgrades

Keep the current contract unless a structurally exposed suited-to-no-trump
upgrade, or a same-suit jump to 20 with an exposed trump continuation, shows a
clear gain on 24 fresh paired deals. This check uses the known hand and legal
preparation plan, not live hidden cards, and applies with or without a public
chip ledger. Incomplete or inconclusive confirmation retains the current
contract. Fast nested trials do not run the extra comparison.

When a no-trump challenger is exposed, also retain up to two current-suit
alternatives that preserve a longer promotable side run. Immediate discard
points alone should not remove those alternatives from settlement comparison.

### Explicit no-trump handoffs

When the declarer cashes an outside ace on the first trick and immediately
leads a low card in the nominated Mighty's suit, the Mighty friend should
secure the lead unless the allied trick is already secure or an ordinary
card can securely take it. The rollout must not override this clear request.

For a Joker friend who wins the declarer's low opening with an ordinary card,
prefer returning the opened suit when several higher cards were removed and
little ordinary opposition remains, unless a different main suit has been
shown. After the friend leads Joker, the declarer merely following the called
suit is not evidence of a request. A separately supported return uses the
highest available ordinary card of that suit.

### 15노: 스페이드로 마이티를 빼고 조커프가 선 회수

- 마이티·조커가 모두 없고 조커콜을 직접 보유하거나 묻은 15노에서만 검토한다.
- K부터 이어지는 삽 상위 3장 이상, 별도 문양의 탑카 3장과 4장 이상 길이, 두 줄 합계 탑카 7장 이상을 1차 기준으로 쓴다. 이는 후보 생성 조건이지 승률 보장이나 15노 비딩 강제 조건이 아니다.
- 삽 상위로 마이티를 압박한다. 야당 마이티가 그 수순을 끊으면, 주공이 자유롭게 버릴 수 있는 경우 회수 탑을 남기고 반환받을 문양을 보여준다.
- 조커프는 공개 수순과 주공의 다른 문양 버림을 보고 실제로 반환할 카드가 있을 때 조커를 쓴다. 따라 낸 카드나 아직 내지 않은 카드는 반환 요청이 아니다. 조커콜로 무력화된 구에서도 수순을 강행하지 않는다.
- 후보는 다른 공약·프렌드와 칩 정산 비교를 거친다. 준비 단계와 실제 플레이 모두 상대 비공개 손패를 들여다보지 않는다.

### 기루를 포기하고 한 단계 높은 노기루를 부를 때

- 바닥과 묻기가 확인된 뒤, 기루에서 하던 메인이 노기루에서도 스스로 서는지 먼저 본다. 명백하게 서는 다른 긴 문양을 새 메인으로 쓸 수 있으면 그것도 고려한다.
- 기루가 있든 없든 내줘야 할 사이드 구와, 기루를 없앴기 때문에 새롭게 선을 잃는 구는 다르다. 16기루→17노나 18기루→19노처럼 후자가 의심되면, 같은 샘플 패분배에서 기존 기루와 노기루의 칩 정산을 다시 비교한다. 예정대로 한 구 내주고 메인을 회수한 것은 탈락 사유가 아니다. 같은 분배에서 어느 쪽이 연속 실점·백런을 늘렸는지 양쪽 방향을 같이 본다.
- 프렌드가 자기 탑을 돌릴 때 주공이 다른 문양을 버렸는지는 별도로 기록한다. 프렌드가 준 버림 기회를 메인이 끊긴 것을 상쇄하는 보장으로 계산하지 않는다. 이 기록은 실제 버림을 포착하지만, 그 카드가 나중에 반드시 질 카드였다는 뜻은 아니다.
- 실제 상대 손패를 판단에 사용하지 않는다. 모의 배패에서만 야당에게 메인 문양이 몰렸는지, 외부 최상위패가 프렌드에게 갔는지 기록한다. 같은 분배를 양쪽에 적용한다. 다양한 인간 야당 성향을 서로 바꿔 끼워 비교하는 것은 아직 별도 검증 대상이다.

### 지정 K 프렌드로 초구 선을 넘기는 승격

- 마이티·조커를 보유하고 긴 메인이 있을 때, 별도 문양의 일반 A는 보존하고 바깥 K를 프렌드로 지정해 낮은 카드로 만나는 수순을 공약 후보에 넣는다.
- 지정 K 프렌드는 주공의 손을 알지 못한다. 공개된 지정 카드와 주공의 초구 문양이 일치하고 현재 승자를 이길 수 있으면 K로 받고, 여당이 이미 확실히 이기거나 앞에서 간을 맞아 K가 못 이기는 경우에는 아낀다.
- 20은 강제하지 않는다. 공약·묻기·프렌드·초구를 함께 비교하고, 20의 이득은 별도 같은 배패 비교를 통과해야 한다.

### 네 장 기루에서의 지정 프렌드 반환

- 기루 수순은 즉시 탑카가 없더라도 기루 네 장과 마이티·조커가 모두 남으면 비교한다. 프렌드에게 받을 구와 사이드 물패, 기루를 돌리는 동안 내주는 구를 별도로 센다.
- 예를 들어 바깥 기루가 아홉 장이면, 지정 프렌드에게 돌릴 기루가 있다는 조건에서 약 60%의 무정보 분배에서 각 야당 기루가 세 장 이하다. 세 바퀴 중 두 구를 자기 마이티·조커로 받아낼 수 있을 때의 한 구를 기본으로 보고, 한 야당에게 네 장 이상 몰리거나 프렌드가 못 돌리는 경우도 실제 비교에 남긴다.
- 이 조건부 계산은 자리별 실제 분포나 프렌드의 실제 반환을 안다는 뜻이 아니다. 예정된 한 구 양보를 바로 실패로 처리하지 않지만, 높은 공약은 실행 가능한 수순과 별도 칩 정산 비교가 필요하다. 이 완화는 노기루에 그대로 적용하지 않는다.

### 첫 16기루에 지정 K 승격 수순으로 응수 검토

- 5인 입찰에서 상대가 첫 공약으로 16기루를 냈고 주공 후보 본인의 첫 응답일 때만, 손패에 기루 네 장 이상·마이티·조커·지정 K 초구 진입이 같이 보이면 최저 합법 17기루를 비교 후보로 올린다. 기존 공약 자격/상한을 전역에서 올리거나 17을 강제하지 않는다.
- 초기 16기루에 자연스럽게 대응하지 못하는 입찰 모형의 빈자리는, 그 상대가 공개 문양의 16을 감당할 법하게 평가되는 모의 패만 받아 채운다. 실제 상대 패가 보이는 것은 아니며, 뽑은 같은 분배에서 PASS와 17을 각각 실행한다.
- 이 경로는 짝비교 6쌍 이상을 요구하고 최대 12쌍까지 확인한다. 시간이 부족하거나 칩 이득이 분명하지 않으면 PASS. 기존 상향에서의 큰 붕괴 손실도 피한다.

### 노기루에서 프렌드에게 ‘1구 해줘’

- 메인에 확실한 탑이 이어지고, 낮은 사이드를 내면 그 문양이 비며, 버릴 다른 물패가 있을 때만 별도 수순을 평가한다. 메인 자체가 약한 패를 이 수순으로 구제하지 않는다.
- 첫 후보는 주공 마이티로 선을 유지한 뒤 빈 문양이 될 낮은 카드로 조커프를 부르는 경우다. 두 특수 카드가 빠진 뒤 프렌드가 그 문양의 확실한 탑을 낼 수 있으면 한 구를 더 먹는다. 주공은 자기 패에 그 문양이 없을 때만 그 승구에 사이드 물패를 버린다. 프렌드는 주공의 싱글턴이나 묻은 패를 알지 못한다.
- 프렌드가 이미 안전한 탑을 정리하는 상황에서는 두 특수 카드가 밖에 없고 공개적으로 확인된 주공의 보이드가 있으면 그 문양을 먼저 택한다. 단지 주공이 전에 A를 냈다고 보이드로 보지 않는다.
- 이 수순은 후보일 뿐이다. 낙찰 이후 같은 배분으로 기존 수순과 실제 칩 정산을 비교하고, 우위가 확인되지 않으면 기존 쪽을 유지한다. 노기루 토스나 낙찰 전 첫 입찰을 이 수순으로 바꾸지는 않는다.

### 노기루 토스와 낙찰 전 후보 비교

- 토스는 주공의 메인이 막혔을 때 선을 되받는 수순이 아니다. 현재 후보는 마이티와 조커를 모두 확보하고, 메인이 네 장 이상 이어진 탑이며, 다른 문양에는 독립적인 회수 탑이 없는 경우다. 상대가 15 이상 불렀던 문양의 외부 일반 A와 주공의 낮은 카드가 있으면 그 A 프렌드로 넘기는 수순을 시험한다. 비딩은 그 문양을 검토할 근거일 뿐 A나 K의 실제 위치를 알려주지는 않는다.
- 주공은 메인과 이미 확보한 특수 승구를 먼저 쓰고, 남은 자기 탑이 없을 때 낮은 카드로 넘긴다. 프렌드는 공개된 연속 승구와 자기 A로 요청을 알아차리고 자기 탑을 더 걷는다. 주공의 계획은 주공에게만 보인다. 프렌드 쪽에 추가 탑이 없으면 보장된 승구로 세지 않는다.
- 바닥을 가상으로 받은 뒤 빠른 입찰 시뮬레이션도 두 지원 수순을 후보에 포함한다. 5인 첫 응수에서 합법적인 15노 후보가 없으면 일부 적합한 패에서만 패스 및 기존 문양 후보와 함께 한 번 더 검토한다. 잘못 맞은 바닥의 기루 전환을 포함해 평가하며, 노기루를 자동 선택하는 규칙은 아니다.

### 16노 첫 응수와 한 번 부른 뒤의 재입찰

- 상대 첫 16기루에 대한 16노 후보도 자기 메인과 지원 수순이 있는 패만 검토한다. 같은 조건에서 지정 K로 받는 기루 후보가 있어도 함께 비교한다. 상대가 이미 16노면 이 규칙으로 노기루를 올리지 않는다.
- 앞서 진짜 기루 공약을 한 번 했고 상대 16·17기루가 서 있으면, 준비된 지원 수순이 있는 패에 한해 같은 높이의 노기루를 패스와 현실적인 한 단계 높은 기루 후보에 견준다. 상대의 합법적인 재응수를 가상 입찰에 반영하고, 상대 공개 공약에 맞는 가상 배패를 사용한다.
- 빠른 평가에는 최소 여섯 쌍을 요구한다. 노기루가 패스와 경쟁력 있는 기루 쪽보다 칩에서 앞선다는 근거가 있으면 채택한다. 핸드가 무너져 백런한 후보는 빼고, 짝비교 표본이 부족하면 원래 입찰 판단으로 돌아간다. 반복 재입찰과 상대 노기루에 대한 재상향에는 별도 확대를 하지 않는다.

## C22 마이티 위치와 주공 조커 회수 비교

일반 카드로 선 문양을 못 따르면 그 문양의 마이티도 보유할 수 없다. 조커나 마이티를 직접 낸 행동에는 적용하지 않는다. 스페이드 기루에서는 ♦A가 대상이다.

기본 적용 시 DeclarerRecoveryTest 하트 반환에서 앞선 7수가 같아도 후속 모의 대국이 달라졌다. 16배분에서 ♥6과 조커가 각 1회 성공하고 정산 합계는 −146과 −138이었다. 별도 128배분에서는 ♥6과 조커가 8회와 4회 성공하고 합계는 −1102와 −1212였다. 다이아 반환에서는 ♦9와 조커가 11회와 3회 성공하고 합계는 −1138과 −1572였다. 두 사례의 결과로 다른 국면의 우위를 확정하지 않는다.

기루 승격용 조커와 일반패 두 후보만 비교하는 주공의 실전 회수 판단에서 성공 횟수가 같고 조커에 가장 유리했던 한 배분을 제외하면 정산 우위가 사라질 때 조커를 보존한다. 기본 16배분을 유지하며 판단 사유에 표시한다.

## 검수 인계 후속 · 반복 사이드 반환

기루 공약에서 프렌드가 이미 한 번 돈 비기루 문양을 다시 냈을 때, 기존 recoverRepeatedSideReturn은 뒤에 남은 자리가 없어도 마이티를 먼저 썼다. 이제 현재 선두를 이기는 합법 일반패가 있고 공개 정보로 뒤 자리의 역전이 불가능하면 그 일반패 중 가장 싼 패를 낸다. 이미 간이 나왔거나 뒤의 간을 배제할 수 없다면 기존 마이티 회수 판단을 유지한다.

OperatingPlanTest.declarerUsesOrdinaryAceOnRepeatedSideReturn에서 17♠ 주공이 ♥6·J·7·8 뒤 ♥A로 잡고 ♦A를 남긴다. repeatedSideReturnAlreadyRuffedNeedsMighty는 마지막 ♥8을 ♠7로 바꾼 반례다. 두 국면 모두 합성 검사이며 공약 판단은 바꾸지 않았다.
