package mighty.ai.play.declarer;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import mighty.ai.play.JokerSuitPlan;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlaySupport;
import mighty.ai.play.SuitDevelopment;
import mighty.ai.play.SpecialCardPlan;
import mighty.game.Seat;
import mighty.game.action.Action;
import mighty.game.action.JokerLead;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** 선출과 흘림으로 다음 구의 조커콜을 허용하는지 자기 패와 공개 정보로 비교합니다. */
final class NoTrumpJokerExposure {
  private enum LeadOutlook {
    OWN_SIDE,
    SAFE_HANDOFF,
    EXPOSED
  }

  private NoTrumpJokerExposure() {}

  static PlayDecision avoidCall(DeclarerPosition position, PlayDecision planned) {
    var view = position.view();
    var facts = position.facts();
    var gun = Rules.gun(Trump.NO_TRUMP);
    var mightyCard = Rules.mighty(Trump.NO_TRUMP);
    if (view.contract().trump() != Trump.NO_TRUMP
        || view.trickNumber().isLast()
        || planned.action().card() == Joker.INSTANCE
        || !view.hand().contains(Joker.INSTANCE)
        || !facts.cards().outsideCards().contains(gun)
        || facts.cards().isDesignatedFriendCard(gun)) {
      return planned;
    }
    Set<Seat> holders = facts.locations().possibleHolders(gun);
    Set<Seat> callers = holders.stream()
        .filter(seat -> !facts.teams().isAlly(seat))
        .collect(Collectors.toUnmodifiableSet());
    if (callers.isEmpty()) return planned;
    if (view.hand().contains(mightyCard)) {
      if (!planned.action().card().equals(mightyCard)
          || !view.trick().isEmpty() && facts.conditions().jokerCalled()) return planned;
      if ((position.trial().crossSuit() || planned.purpose() == PlayDecision.Purpose.MIGHTY_MAIN_DEVELOPMENT)
          && !view.trick().isEmpty() && facts.isSecured(new PublicPlay(view.self(), planned.action()))) {
        var returned = facts.conditions().leadSuit();
        if (planned.purpose() == PlayDecision.Purpose.MIGHTY_MAIN_DEVELOPMENT
            && position.inSuit(returned).stream()
                .anyMatch(a -> !a.card().equals(mightyCard) && facts.isMasterLead(a))) {
          return planned;
        }
        // 추종 가능한 카드만 보면 다른 문양의 연속 승구가 사라진다.
        if (position.trial().crossSuit() && facts.teams().isAlly(view.trick().get(0).seat())) {
          for (Suit suit : Suit.values()) {
            if (suit != returned && uninterruptedRun(position, suit, false)) return planned;
          }
        }
      }
      return preserveMighty(position, planned, callers, gun);
    }
    // 마이티가 원래 없었던 판과 달리, 스스로 보호를 없앤 뒤에는 보유자 미확정도 위험을 남깁니다.
    if (view.trick().isEmpty() && !SpecialCardPlan.usedOwnMighty(view)
        && holders.size() == view.context().playOrder().seats().size() - 1) return planned;
    if (outlook(position, planned.action(), callers, gun) != LeadOutlook.EXPOSED) {
      return planned;
    }

    List<Action> wins = new ArrayList<>();
    List<Action> handoffs = new ArrayList<>();
    for (Action alternative : position.ordinary()) {
      if (alternative.equals(planned.action())) {
        continue;
      }
      switch (outlook(position, alternative, callers, gun)) {
        case OWN_SIDE -> wins.add(alternative);
        case SAFE_HANDOFF -> {
          // 콜을 못 하는 야당에 선을 주더라도 확실히 더 많은 점수를 보태지는 않습니다.
          if (alternative.card().points() <= planned.action().card().points()) {
            handoffs.add(alternative);
          }
        }
        case EXPOSED -> { }
      }
    }
    if (!wins.isEmpty()) {
      return new PlayDecision(
          PlaySupport.cheapest(wins, view), "조커콜을 피하도록 일반 카드로 여당이 선을 확보합니다.");
    }
    if (!handoffs.isEmpty()) {
      return new PlayDecision(
          PlaySupport.cheapest(handoffs, view), "콜 카드를 가질 수 없는 자리로 선을 넘겨 조커를 남깁니다.");
    }
    return useJoker(position, planned.action(), callers, gun)
        .map(action -> new PlayDecision(action, "야당의 다음 구 조커콜에 앞서 조커로 선을 확보합니다."))
        .orElse(planned);
  }

  // 마이티로 이긴 다음 구 또는 현재 선에서 일반 탑을 걷고 9구 이내에 조커를 쓸 수 있는가.
  // 선을 넘기는 대안과 비교할 때는 남은 외부 문양까지 전부 소진할 수 있는 경우만 보호한다.
  private static boolean uninterruptedRun(DeclarerPosition position, Suit suit, boolean leading) {
    var view = position.view();
    var facts = position.facts();
    var held = SuitDevelopment.analyze(view, facts, suit).held();
    int tops = 0;
    while (tops < held.size() && facts.isSuitTop(held.get(tops))) tops++;
    if (tops < (leading ? 1 : 2) || tops == held.size()
        || view.trickNumber().value() + (leading ? 0 : 1) + tops > 9) return false;
    return !leading || facts.cards().outsideCards(suit).size() <= tops + 1;
  }

  static boolean interruptsSafeRun(
      DeclarerPosition position, PlayDecision planned, PlayDecision alternative) {
    var view = position.view();
    var facts = position.facts();
    if (view.contract().trump() != Trump.NO_TRUMP || !view.trick().isEmpty()
        || !(planned.action().card() instanceof StandardCard top)
        || !view.hand().contains(Joker.INSTANCE) || !SpecialCardPlan.usedOwnMighty(view)
        || !facts.isSuitTop(top) || !uninterruptedRun(position, top.suit(), true)) return false;
    var gun = Rules.gun(Trump.NO_TRUMP);
    if (!facts.cards().outsideCards().contains(gun) || facts.cards().isDesignatedFriendCard(gun)) {
      return false;
    }
    var callers = facts.locations().possibleHolders(gun).stream()
        .filter(seat -> !facts.teams().isAlly(seat)).collect(Collectors.toSet());
    return !callers.isEmpty()
        && outlook(position, alternative.action(), callers, gun) == LeadOutlook.EXPOSED;
  }

  private static PlayDecision preserveMighty(
      DeclarerPosition position, PlayDecision planned, Set<Seat> callers, StandardCard gun) {
    var view = position.view();
    var facts = position.facts();
    var ordinary = position.ordinary().stream()
        .filter(a -> outlook(position, a, callers, gun) == LeadOutlook.OWN_SIDE).toList();
    if (!ordinary.isEmpty()) {
      return new PlayDecision(PlaySupport.cheapest(ordinary, view),
          "야당의 콜 카드가 남아 있어 일반 카드로 선을 지키고 마이티로 조커를 보호합니다.", true);
    }
    if (view.trickNumber().isFirst()) return planned;
    var jokers = position.legal().stream().filter(a -> a.card() instanceof Joker)
        .filter(a -> outlook(position, a, callers, gun) == LeadOutlook.OWN_SIDE).toList();
    if (jokers.isEmpty()) return planned;
    var action = view.trick().isEmpty() ? JokerSuitPlan.choose(jokers, view, facts) : jokers.get(0);
    return new PlayDecision(action,
        "야당이 콜하기 전에 조커로 이기고 마이티를 다음 회수에 남깁니다.", true);
  }

  private static Optional<Action> useJoker(
      DeclarerPosition position, Action planned, Set<Seat> callers, StandardCard gun) {
    var view = position.view();
    var facts = position.facts();
    if (view.trickNumber().isFirst()) {
      return Optional.empty();
    }
    var winning = position.legal().stream()
        .filter(action -> action.card() == Joker.INSTANCE)
        .filter(action -> outlook(position, action, callers, gun) == LeadOutlook.OWN_SIDE)
        .toList();
    if (winning.isEmpty()) {
      return Optional.empty();
    }
    if (!view.trick().isEmpty()) {
      // 점수 없는 구에서 조커를 쓸 때는 그 선으로 이어갈 자기 승리 카드가 있어야 합니다.
      return facts.trickPoints() > 0
              || position.ordinary().stream().anyMatch(facts::isMasterLead)
          ? Optional.of(winning.get(0))
          : Optional.empty();
    }
    boolean hasEntry = position.ordinary().stream().anyMatch(facts::isMasterLead);
    // 열린 구의 점수만 기대해 조커를 쓰면 남은 물패로 선을 다시 넘길 수 있습니다.
    var useful = hasEntry ? winning : winning.stream()
        .filter(action -> developsLead(position, (JokerLead) action))
        .toList();
    if (useful.isEmpty()) {
      return Optional.empty();
    }
    var sameSuit = useful.stream()
        .filter(action -> ((JokerLead) action).declaredSuit() == ((StandardCard) planned.card()).suit())
        .findFirst();
    return sameSuit.or(() -> Optional.of(JokerSuitPlan.choose(useful, view, facts)));
  }

  private static boolean developsLead(DeclarerPosition position, JokerLead joker) {
    var suit = joker.declaredSuit();
    var held = position.inSuit(suit);
    if (held.isEmpty()) {
      return false;
    }
    var outside = position.facts().cards().outsideCards(suit);
    var top = (StandardCard) PlaySupport.highest(held).card();
    boolean canPeelLastBlocker =
        outside.stream().filter(card -> card.rank().value() > top.rank().value()).count() == 1;
    return canPeelLastBlocker
        || top.points() > 0 && outside.stream().anyMatch(card -> card.points() > 0);
  }

  private static LeadOutlook outlook(
      DeclarerPosition position, Action action, Set<Seat> callers, StandardCard gun) {
    var view = position.view();
    var facts = position.facts();
    var opening = view.trick().isEmpty() ? action : view.trick().get(0).action();
    var conditions = Rules.conditionsFor(Trump.NO_TRUMP, view.trickNumber(), opening);
    var winner = facts.currentWinner().orElse(new PublicPlay(view.self(), action));
    if (Rules.strength(action.card(), conditions) > Rules.strength(winner.action().card(), conditions)) {
      winner = new PublicPlay(view.self(), action);
    }
    boolean ownSide = facts.teams().isAlly(winner.seat());
    if (!ownSide && callers.contains(winner.seat())) {
      return LeadOutlook.EXPOSED;
    }
    int winningRank = Rules.strength(winner.action().card(), conditions);
    for (var card : facts.cards().outsideCards()) {
      if (Rules.strength(card, conditions) <= winningRank || facts.cards().isDesignatedFriendCard(card)) {
        continue;
      }
      for (Seat seat : facts.locations().possibleHolders(card)) {
        if (!facts.remainingSeats().contains(seat) || facts.teams().isAlly(seat)) {
          continue;
        }
        ownSide = false;
        // 총으로 이겼다면 그 카드가 이번 구에 공개돼 다음 구에는 콜할 수 없습니다.
        if (!card.equals(gun) && callers.contains(seat)) {
          return LeadOutlook.EXPOSED;
        }
      }
    }
    return ownSide ? LeadOutlook.OWN_SIDE : LeadOutlook.SAFE_HANDOFF;
  }
}
