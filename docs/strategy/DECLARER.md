# 주공 운영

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

Enabled by default on the personal branch; disable with `-Dmighty.ai.promotionFriend=false`.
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

### 프렌드 승구에 막힌 사이드 점수카드 정리

- 기루 공약에서 주공이 자유롭게 버릴 수 있고 공개된 프렌드가 구를 확실히 이긴다면, 낮은 카드로도 나중에 내줄 수 있는 구에 막힌 점수카드를 굳이 남기지 않는다. 다른 문양의 이미 확보된 탑은 보존한다.
- 외부 상위가 그 문양의 낮은 카드로 몇 번 버틸 수 있는지, 내 낮은 카드와 남은 구가 충분한지, 선을 다시 얻을 수 있는지 함께 본다. 조커를 문양 지정에 쓰면 다시 회수에 쓰는 것으로 계산하지 않는다. 실제로 개발할 수 있는 문양 또는 이미 승격된 카드는 그대로 보호한다.
- 야당의 조커·마이티·간이 현재 구를 가져갈 수 있으면 이 정리를 적용하지 않는다. 특정 랭크, 문양, 이전 선출 여부는 조건이 아니다. 해당 선택은 실제 플레이와 입찰 평가의 공통 플레이 정책에서 사용한다.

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

### D08-R-M01: 같은 문양에 A 선출 한 번을 남기는 회수

정리 중인 노기루 메인을 확정 프렌드가 반환하면 마이티로 받는 편이 A를 남겨 그 문양을 한 번 더 돌릴 수 있다. 선을 나중에 어디서든 회수하는 쓸모와 다르다. 원본 L6에서는 A→조커 순환으로 외부 K가 떨어졌지만, 같은 공개 수순에서도 K가 이를 버티는 배분은 마이티를 남긴 경로가 유리했다. 조커가 없거나 K가 이미 나왔거나 다른 문양 반환일 때 자동 적용하지 않는다. [실전·경량 원본, 조건부 반례](../testing/fifteen-fight/d08r-mighty-rotation.md).


### D15: 프렌드의 확정 노기루 승구와 연속 선출 보호

- 노기루 주공은 공개된 프렌드가 현재 이기고, 뒤 자리에서도 합법적으로 넘을 수 있는 카드가 없으면 선을 굳이 빼앗지 않는다. 주공이 직접 가진 상위 카드나 묻은 카드는 외부 위협이 아니다. 아직 유효한 외부 마이티·조커, 남은 자리, 공개 보이드와 추종 조건은 실제 판정에 포함한다.
- 다음 구는 다시 판정한다. 앞에서 한 번 양보했다는 이유만으로 회수하거나, 뒤에서 프렌드가 다시 이길 것이라 가정하지 않는다. 보존할 승구, 안전하게 실을 수 있는 점수, 연결 카드를 우선한다. 명시적 토스 후 회수 계획과 조커를 사용할 마지막 기회는 기존 운영 평가에 맡긴다.
- 프렌드의 승리가 불확실하면 양보를 강제하지 않는다. D08-R을 포함한 기존 회수 후보가 경쟁하며, 외부 상위 카드가 실제 소진된 뒤에는 다음 조커 지정의 이득을 다시 따져야 한다. 숨은 프렌드 손패를 읽지 않는다. 기루에는 적용하지 않는다. [D15 검증](../testing/fifteen-fight/d15-integration.md).

### D18: 먼저 맞기 (기루·노기루)

마지막 물패를 피할 수 없고 다른 패가 승구라면, 기루나 탑 카드를 모두 털기 전에 저렴하게 맞는 경로를 비교한다. 야당의 문양 추종 의무가 아직 살아 있을 때는 다른 문양의 점수카드를 집중시키기 어렵다. 기루는 남은 통제 기루로 간을 쳐 회수하고, 노기루는 마이티나 유효한 조커를 회수 보험으로 둔다. 나중에 프렌드가 물패를 받아줄 수 있다는 가능성도 함께 평가하되 일률적인 veto로 사용하지 않는다. 풀노, 불확실한 승격, 회수 보험 부족, 실점 예산 초과에는 적용하지 않는다.

D16의 중반 실점 관리와 별개로 후반 한 물패의 시점을 비교하는 정책이다. [D18 검증 및 한계](../testing/fifteen-fight/d18-early-loss.md).
## 개인판 노기루 반환과 실점 관리

- 일반 A 프렌드 직접 호출은 초구프, 사이드 선취와 함께 비교한다. D04-R2 후보 추가와 공약 변경 위험 재확인을 함께 켠다. 지정 프렌드가 반드시 응답하거나 반환한다고 가정하지 않는다.
- 초구를 프렌드가 먹고 선을 유지한 채 호출 문양을 돌리면 마이티로 받고 A를 남기는 선택을 사용한다. 지정 A가 이미 빠진 직접 호출은 외부 상위가 남는지 다시 확인하고 필요한 경우 조커로 돌린다. 확정된 동료 승구는 덮지 않는다.
- 16노에서 일반 상위 프렌드와 선을 주고받을 때 메인 장악을 먼저 확인한다. 여당이 계속 이겼고 잔여 5장 이상일 때 회수 수단이 남고 사이드 비점수 물패가 여럿이면 외톨이를 먼저 내는 선택을 추가한다. 둘 다 소진하면 장악한 메인을 걷는다. 사이드 A를 선취한 뒤 같은 문양이 돌아오면 특수 두 장으로 덮기 전에 외톨이 추종을 검토한다. 실패 가능성을 인정하며 문양별 고정 순위는 두지 않는다.
- D13 후보는 별도 실험으로 유지한다. 주공이 15노 후 16기루를 받아 16노로 낙찰받은 L5 한 손패의 결과만으로 후보 승인 기준을 바꾸지 않는다.

### 개인판 D13-R
16노 낙찰 후 상향 확정 전에 초구프 운영과 같은 16노의 결손 상위 지정프 운영을 대응 비교한다. D13-R만 기본 ON이며 기존 D13은 OFF다. L5에서는 ♥K프가 실전 자율 채택됐다. 별도 24손패는 변화가 없었고 경량 시간 부족은 남아 있다. [검증과 재현](../testing/fifteen-fight/d13r/README.md)
후속 경량 병렬 검증에서 L5의 120ms 초과를 해소했다. 기동 직후나 동시 부하에서는 여전히 원안 복귀가 가능하다.
