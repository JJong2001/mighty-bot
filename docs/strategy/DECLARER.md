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
