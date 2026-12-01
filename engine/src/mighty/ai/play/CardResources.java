package mighty.ai.play;

import mighty.game.Role;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** 점수 여부와 앞으로의 승리·부기루 전개 가치를 분리합니다. */
public final class CardResources {

  private final View view;
  private final PlayFacts facts;

  public CardResources(View view, PlayFacts facts) {
    this.view = view;
    this.facts = facts;
  }

  public record ProtectionOutlook(
      StandardCard highest,
      int lowerCover,
      int minimumRounds,
      int maximumRounds,
      boolean survivesWorst,
      int protectedPoints,
      boolean jokerRemains,
      boolean captureCanReplaceRound,
      boolean callVulnerable) {}

  /** 현재 구의 소비와 이후 일반 상위 회전을 분리한 공통 자원 계산입니다. */
  public ProtectionOutlook after(mighty.game.action.Action action, mighty.model.Suit suit) {
    var mighty = Rules.mighty(view.contract().trump());
    var held =
        view.hand().stream()
            .filter(
                c ->
                    !c.equals(action.card())
                        && c instanceof StandardCard st
                        && st.suit() == suit
                        && !c.equals(mighty))
            .map(StandardCard.class::cast)
            .sorted(
                java.util.Comparator.comparingInt((StandardCard c) -> c.rank().value()).reversed())
            .toList();
    boolean joker = view.hand().contains(Joker.INSTANCE) && !(action.card() instanceof Joker);
    boolean call =
        facts.cards().outsideCards().contains(Rules.gun(view.contract().trump()))
            && facts.locations().possibleHolders(Rules.gun(view.contract().trump())).stream()
                .anyMatch(seat -> !facts.teams().isAlly(seat))
            && !view.hand().contains(mighty);
    if (held.isEmpty()) return new ProtectionOutlook(null, 0, 0, 0, false, 0, joker, false, call);
    var top = held.get(0);
    var blockers =
        facts.cards().outsideCards(suit).stream()
            .filter(
                c ->
                    !c.equals(mighty)
                        && c.rank().value() > top.rank().value()
                        && !facts.locations().possibleHolders(c).isEmpty())
            .toList();
    int maximum = 0, forced = 0;
    java.util.Set<mighty.game.Seat> possible = new java.util.HashSet<>();
    for (var seat : view.context().playOrder().seats()) {
      int count =
          (int)
              blockers.stream()
                  .filter(c -> facts.locations().possibleHolders(c).contains(seat))
                  .count();
      if (count > 0) possible.add(seat);
      maximum =
          Math.max(maximum, Math.min(count, facts.locations().countRange(seat, suit).maximum()));
      forced =
          Math.max(
              forced,
              (int)
                  blockers.stream()
                      .filter(
                          c -> facts.locations().possibleHolders(c).equals(java.util.Set.of(seat)))
                      .count());
    }
    int minimum =
        Math.max(
            forced,
            blockers.isEmpty()
                ? 0
                : (blockers.size() + Math.max(1, possible.size()) - 1)
                    / Math.max(1, possible.size()));
    if (!(view.privateInfo() instanceof mighty.game.observation.DeclarerInfo)) minimum = 0;
    maximum = Math.max(minimum, maximum);
    int cover = held.size() - 1;
    int points = (int) held.stream().filter(c -> c.points() > 0 && facts.isSuitTop(c)).count();
    boolean capture =
        joker
            && !call
            && (!facts.cards().outsideCards().contains(mighty)
                || facts.currentWinner().filter(p -> p.action().card().equals(mighty)).isPresent());
    return new ProtectionOutlook(
        top, cover, minimum, maximum, cover >= maximum, points, joker, capture, call);
  }

  public java.util.Optional<PlayDecision> protectiveJoker(
      java.util.List<mighty.game.action.Action> legal) {
    // 노기루 프렌드는 일반 탑카의 점수를 지키기 위해 주공 지원 수순을 덮지 않습니다.
    if (view.trick().isEmpty()
        || (view.role() == Role.FRIEND && view.contract().trump() == Trump.NO_TRUMP)) {
      return java.util.Optional.empty();
    }
    var joker = legal.stream().filter(a -> a.card() instanceof Joker).findFirst();
    if (joker.isEmpty()) return java.util.Optional.empty();
    var suit = facts.conditions().leadSuit();
    var following =
        PlaySupport.ordinary(legal, view).stream()
            .filter(a -> ((StandardCard) a.card()).suit() == suit)
            .toList();
    if (following.isEmpty()) return java.util.Optional.empty();
    var cheap = PlaySupport.cheapest(following, view);
    var saved = after(joker.get(), suit);
    var spent = after(cheap, suit);
    boolean mighty =
        facts
            .currentWinner()
            .orElseThrow()
            .action()
            .card()
            .equals(Rules.mighty(view.contract().trump()));
    boolean wasted = mighty || facts.allyWinning() || !facts.winningActions().contains(cheap);
    boolean protectsPoints =
        wasted
            && saved.protectedPoints() > spent.protectedPoints()
            && following.stream().noneMatch(a -> a.card().points() == 0);
    boolean establishesDefense =
        view.contract().trump().matches(suit)
            && saved.survivesWorst()
            && !spent.survivesWorst()
            && (mighty && !spent.captureCanReplaceRound()
                || !facts.allyWinning()
                    && facts.winningActions().contains(joker.get())
                    && facts.currentWinner().orElseThrow().action().card()
                        instanceof StandardCard blocking
                    && saved.highest() != null
                    && blocking.suit() == suit
                    && blocking.rank().value() > saved.highest().rank().value());
    boolean protectsRuffReserve = false;
    if (mighty
        && view.role() == Role.OPPOSITION
        && !facts.allyWinning()
        && view.contract().trump().matches(suit)
        && joker.get() instanceof mighty.game.action.JokerFollow
        && !view.trickNumber().isFirst()
        && !view.trickNumber().isLast()) {
      long pointTrumps = following.stream().filter(a -> a.card().points() > 0).count();
      // 점수 기루 한 장과 그 받침만 남기는 데에는 조커의 다음 승리 기회를 우선합니다.
      if (saved.lowerCover() == 1 && pointTrumps == 1) {
        establishesDefense = false;
      }
      // 상위를 지킬 수 있더라도 물패 한 장이 남으면 다른 문양에서 간할 선택지가 생깁니다.
      protectsRuffReserve =
          pointTrumps > 1
              && cheap.card().points() == 0
              && saved.callVulnerable()
              && spent.survivesWorst()
              && saved.lowerCover() > saved.maximumRounds()
              && hasSideRuffOpportunity(suit);
    }
    if (protectsPoints || establishesDefense || protectsRuffReserve)
      return java.util.Optional.of(
          new PlayDecision(
              joker.get(),
              protectsPoints
                  ? "비점수 조커로 독립적인 일반 탑의 점수를 보호합니다."
                  : protectsRuffReserve
                      ? "마이티 구에 조커를 써서 점수 기루와 별도로 다음 사이드 간에 쓸 기루를 남깁니다."
                      : mighty
                          ? "현재 마이티 구의 물패 소비를 피하고 콜로 사라질 수 있는 조커 대신 장수 수비를 확립합니다."
                          : "조커로 현재 상위를 포획하고 남긴 받침으로 다른 상위를 버텨 일반 점수 기루를 살립니다."));
    return java.util.Optional.empty();
  }

  private boolean hasSideRuffOpportunity(Suit trump) {
    return java.util.Arrays.stream(Suit.values())
        .filter(suit -> suit != trump)
        .filter(suit -> facts.locations().countRange(view.self(), suit).maximum() == 0)
        .anyMatch(suit -> facts.cards().outsideCount(suit) > 0);
  }

  public boolean reserved(Card card) {
    if (!(card instanceof StandardCard standard)) {
      return true;
    }
    return card.equals(Rules.mighty(view.contract().trump()))
        || facts.isSuitTop(card)
        || mighty.ai.play.friend.FriendReturnReserve.protects(view, card)
        || mighty.ai.play.opposition.OppositionGuards.protectsDevelopment(
            view, facts, standard.suit())
        || primaryWinner(standard)
        || developmentRole(standard);
  }

  private boolean primaryWinner(StandardCard card) {
    if (view.role() != mighty.game.Role.DECLARER
        || view.contract().trump() != mighty.model.Trump.NO_TRUMP) {
      return false;
    }
    java.util.List<Card> original = new java.util.ArrayList<>(view.hand());
    facts.cards().publicHistory().completedPlays().stream()
        .filter(p -> p.seat().equals(view.self()))
        .forEach(p -> original.add(p.action().card()));
    var hand = mighty.ai.bidding.BiddingHand.from(original);
    var primary =
        java.util.Arrays.stream(mighty.model.Suit.values())
            .max(
                java.util.Comparator.<mighty.model.Suit>comparingInt(s -> hand.holding(s).size())
                    .thenComparingInt(s -> -s.ordinal()))
            .orElseThrow();
    return card.suit() == primary;
  }

  private boolean developmentRole(StandardCard card) {
    if (view.contract().trump().matches(card.suit())) {
      return false;
    }
    var plan = SuitDevelopment.analyze(view, facts, card.suit());
    // Q와 낮은 탐색 카드는 남기고 T 같은 중간 비탑 점수는 동료에게 지원할 수 있습니다.
    return plan.canDevelop()
        && (plan.held().get(0).equals(card) || plan.probingCard().equals(card));
  }

  /** 실제 운영 문양의 수비 장수는 다른 문양의 독립 탑카보다 먼저 보존합니다. */
  public int retentionPriority(Card card) {
    if (!(card instanceof StandardCard standard)
        || card.equals(Rules.mighty(view.contract().trump()))) {
      return 3;
    }
    if (mighty.ai.play.opposition.OppositionGuards.protectsDevelopment(
        view, facts, standard.suit())) {
      return 2;
    }
    return reserved(card) ? 1 : 0;
  }

  /** 일반 물패를 먼저 버리되, 확인된 수비의 받침까지 점수보다 먼저 버리지는 않습니다. */
  public int discardTier(Card card) {
    int retention = retentionPriority(card);
    if (retention >= 2) {
      return retention;
    }
    return card.points() == 0 ? 0 : 1;
  }

  /** 강제 따라내기 등 보존할 수 없는 경우에는 손실이 작은 자원부터 선택합니다. */
  public int preservationCost(Card card) {
    if (card.equals(Rules.mighty(view.contract().trump()))) {
      return 2100;
    }
    if (card instanceof Joker) {
      return 2000;
    }
    StandardCard standard = (StandardCard) card;
    return retentionPriority(card) * 500
        + (view.contract().trump().matches(standard.suit()) ? 100 : 0)
        + standard.rank().value();
  }
}
