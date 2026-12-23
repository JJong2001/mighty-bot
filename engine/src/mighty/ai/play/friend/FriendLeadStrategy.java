package mighty.ai.play.friend;

import java.util.*;
import mighty.ai.play.*;
import mighty.game.TrickNumber;
import mighty.game.action.*;
import mighty.game.friend.CardFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.*;

/**
 * 선을 먹은 목적은 주공에게 연결하는 것입니다. 특수카드 순서가 반환을 가로막지 않습니다.
 */
final class FriendLeadStrategy {

  private FriendLeadStrategy() {
  }

  static PlayDecision choose(View view, PlayFacts facts, List<Action> legal) {
    List<Action> ordinary =
        PlaySupport.ordinary(legal, view).stream().filter(a -> !((StandardPlay) a).call()).toList();
    var orderedFullReturn = NoTrumpReturn.afterOrderedFullCall(view, facts, ordinary);
    if (orderedFullReturn.isPresent()) return orderedFullReturn.get();

    var midToss = NoTrumpMidTossFriend.choose(view, facts, ordinary);
    if (midToss.isPresent()) return midToss.get();
    var openingHonorReturn = NoTrumpReturn.afterOpeningHonorSignal(view, facts, ordinary);
    if (openingHonorReturn.isPresent()) return openingHonorReturn.get();
    var extraSupport = NoTrumpReturn.afterExtraSupportCall(view, facts, ordinary);
    if (extraSupport.isPresent()) {
      return extraSupport.get();
    }
    var conversionReturn = NoTrumpReturn.afterJokerConversionCall(view, facts, ordinary);
    if (conversionReturn.isPresent()) {
      return conversionReturn.get();
    }
    List<Action> jokers =
        legal.stream()
            .filter(JokerLead.class::isInstance)
            .filter(
                a ->
                    !view.contract().trump().matches(((JokerLead) a).declaredSuit())
                        || new TrumpControl(view, facts).needsSpecialSweep())
            .toList();
    if (view.contract().trump() != Trump.NO_TRUMP
        && view.friendSelection() == mighty.game.friend.SpecialFriend.FIRST_TRICK
        && view.context().history().size() == 1) {
      var firstReturn = FriendReturnPlan.choose(view, facts, ordinary);
      if (firstReturn.isPresent() && (!view.hand().contains(Joker.INSTANCE)
          || facts.isSuitTop(firstReturn.get().action().card()))) {
        return firstReturn.get();
      }
    }
    var openingNoTrumpReturn = NoTrumpReturn.afterFirstFriendNonMainOpening(view, facts, ordinary);
    if (openingNoTrumpReturn.isPresent()) return openingNoTrumpReturn.get();
    // Continue a live trump draw instead of opening an unsecured side into an enemy Joker.
    var drawing = liveTrumpReturnAgainstJoker(view, facts, ordinary);
    if (drawing.isPresent()) {
      var securedCash = FriendSideCash.choose(view, facts, ordinary.stream()
          .filter(a -> facts.board().planAfter(view, a).leadProspect()
              == BoardInference.LeadProspect.OWN_SIDE)
          .toList());
      return securedCash.orElseGet(drawing::orElseThrow);
    }
    var cash = FriendSideCash.choose(view, facts, ordinary);
    if (cash.isPresent()) {
      return cash.get();
    }
    var calledReturn = NoTrumpReturn.afterFullFriendCall(view, facts, ordinary);
    if (calledReturn.isPresent()) {
      return calledReturn.get();
    }
    var transition = FriendReturnTransition.choose(view, facts, ordinary);
    if (transition.isPresent()) {
      return transition.get();
    }
    var requested = NoTrumpReturn.choose(view, facts, ordinary);
    if (requested.isPresent()) {
      return requested.get();
    }
    var sideRequest = FriendSupportIntent.sideRequest(view);
    if (FriendSupportIntent.preserveJoker(view, facts) && sideRequest.isPresent()) {
      var returning =
          ordinary.stream()
              .filter(a -> ((StandardCard) a.card()).suit() == sideRequest.get())
              .toList();
      if (!returning.isEmpty()) {
        return decision(PlaySupport.highest(returning), "일반 카드로 요청을 해결했으므로 조커를 남기고 요청 문양을 반환합니다.");
      }
    }
    boolean alreadyCashedTrump = false;
    if (view.contract().trump() != Trump.NO_TRUMP) {
      alreadyCashedTrump =
          view.context().history().stream()
              .anyMatch(
                  trick ->
                      trick.winner().equals(view.self())
                          && view.contract()
                              .trump()
                              .matches(
                                  Rules.conditionsFor(
                                          view.contract().trump(),
                                          trick.number(),
                                          trick.cards().get(0).action())
                                      .leadSuit())
                          && trick.cards().stream()
                              .anyMatch(
                                  play ->
                                      play.seat().equals(view.self())
                                          && play.action().card() instanceof StandardCard card
                                          && view.contract().trump().matches(card.suit())
                                          && !card.equals(Rules.mighty(view.contract().trump()))));
      List<Action> trumps =
          ordinary.stream()
              .filter(a -> view.contract().trump().matches(((StandardCard) a.card()).suit()))
              .toList();
      boolean mightyOnTrump =
          view.context().history().stream()
              .anyMatch(
                  t ->
                      view.contract()
                              .trump()
                              .matches(
                                  Rules.conditionsFor(
                                          view.contract().trump(),
                                          t.number(),
                                          t.cards().get(0).action())
                                      .leadSuit())
                          && t.cards().stream()
                              .anyMatch(
                                  p ->
                                      p.seat().equals(view.self())
                                          && p.action()
                                              .card()
                                              .equals(Rules.mighty(view.contract().trump()))));
      // 일반 탑카가 이어지면 먼저 확인합니다. 조커는 그 연결이 막힐 때 씁니다.
      if (mightyOnTrump && !trumps.isEmpty() && JokerSuitPlan.enemiesMayHoldTrump(view, facts)) {
        Action highest = PlaySupport.highest(trumps);
        if (facts.isSuitTop(highest.card())) {
          return decision(highest, "마이티 다음에는 남은 최고 일반 기루로 연결하고 조커의 선택권을 남깁니다.");
        }
      }
      boolean uncertainReturn =
          !trumps.isEmpty() && trumps.stream().noneMatch(action -> facts.isSuitTop(action.card()));
      var trumpJoker = jokers.stream().filter(a -> leadsTrump(a, view)).findFirst();
      if ((mightyOnTrump || uncertainReturn)
          && !alreadyCashedTrump
          && trumpJoker.isPresent()
          && !view.hand().contains(Rules.mighty(view.contract().trump()))
          && new TrumpControl(view, facts).needsSpecialSweep()) {
        if (view.friendSelection() instanceof CardFriend friend
            && friend.card().equals(Rules.mighty(view.contract().trump()))
            && !trumps.isEmpty()
            && FriendReturnPlan.trumpReturn(view, facts).continues()) {
          Action highest = PlaySupport.highest(trumps);
          if (!needsJokerToKeepPointTrumps(view, facts, ordinary, trumps, highest)) {
            return decision(highest, "일반 기루로 반환하고 조커는 주공의 후속 지원에 남깁니다.");
          }
        }
        return decision(
            trumpJoker.orElseThrow(), "일반 기루 탑카로 연결할 수 없어 조커로 외부 상위를 소모시키고 주공에게 연결합니다.");
      }
    }
    var returning = FriendReturnPlan.choose(view, facts, ordinary);
    if (returning.isPresent()) {
      return returning.get();
    }
    if (!jokers.isEmpty()) {
      var probe = returnDevelopedOpening(view, facts, ordinary);
      if (probe.isPresent()) return probe.get();
    }
    boolean enemyTrump = JokerSuitPlan.enemiesMayHoldTrump(view, facts);
    List<Action> candidates =
        ordinary.stream()
            .filter(
                a -> {
                  Suit suit = ((StandardCard) a.card()).suit();
                  return (enemyTrump || !view.contract().trump().matches(suit))
                      && FriendReturnSafety.allows(suit, view, facts);
                })
            .toList();
    // 안전 후보가 비면 금지 문양 전체를 되살리지 않고, 아래에서 위험을 비교합니다.
    if (!candidates.isEmpty()) {
      ordinary = candidates;
    } else {
      var alternatives =
          ordinary.stream()
              .filter(
                  a ->
                      !((StandardCard) a.card())
                          .suit()
                          .equals(Rules.mighty(view.contract().trump()).suit()))
              .toList();
      if (!alternatives.isEmpty()) {
        ordinary = alternatives;
      }
    }
    List<Action> safeSide =
        ordinary.stream()
            .filter(a -> !view.contract().trump().matches(((StandardCard) a.card()).suit()))
            .filter(
                a ->
                    FriendSideCash.preservesSpecialCards(
                        ((StandardCard) a.card()).suit(), view, facts))
            .filter(a -> sideCanLead(a, view, facts))
            .toList();
    if (!safeSide.isEmpty()) {
      return decision(PlaySupport.highest(safeSide), "장수·문양 소모·간 위험을 확인한 사이드 승리를 확보합니다.");
    }
    var developed = FriendReturnPlan.developedSide(view, facts, ordinary);
    if (developed.isPresent()) return developed.get();
    if (view.contract().trump() != Trump.NO_TRUMP
        && facts.cards().trumps().own().isEmpty()
        && facts.cards().outsideCards().contains(Rules.mighty(view.contract().trump()))) {
      var development =
          ordinary.stream()
              .filter(
                  action ->
                      !FriendReturnSafety.risksMightyAttack(
                          ((StandardCard) action.card()).suit(), view, facts))
              .filter(
                  action ->
                      facts
                          .declarerSuits()
                          .assess(((StandardCard) action.card()).suit())
                          .beyondOpeningSignal())
              .filter(
                  action ->
                      FriendReturnSafety.allows(((StandardCard) action.card()).suit(), view, facts))
              .toList();
      if (!development.isEmpty()) {
        return decision(
            PlaySupport.highest(development), "돌려줄 기루가 없어 주공이 공개한 부기루에 마이티를 쓸 기회를 만듭니다.");
      }
    }
    if (alreadyCashedTrump && !ordinary.isEmpty() && !jokers.isEmpty()) {
      return decision(
          PlaySupport.cheapest(ordinary, view), "기루 탑카로 이미 지원했으므로 일반 카드로 돌리고 조커를 후속 지원에 남깁니다.");
    }
    if (FriendSupportIntent.mightyRemovalRoute(view) && !ordinary.isEmpty() && !jokers.isEmpty()) {
      return decision(
          PlaySupport.cheapest(ordinary, view), "마이티를 제거한 뒤 반환할 주력이 없으므로 조커를 남기고 다른 문양으로 연결합니다.");
    }
    if (!jokers.isEmpty()) {
      var joker = PlaySupport.jokerLead(jokers, view, facts);
      var handoff = returnBeforeJoker(view, facts, ordinary, joker, sideRequest);
      if (handoff.isPresent()) {
        return decision(handoff.get(), "주공이 선을 회수할 수 있어 일반 카드로 넘기고 조커는 사이드 요청에 남깁니다.");
      }
      return decision(joker, "일반 반환 경로가 없어 조커의 문양 선택권으로 연결합니다.");
    }
    List<Action> low = ordinary.stream().filter(a -> a.card().points() == 0).toList();
    return decision(
        PlaySupport.cheapest(!low.isEmpty() ? low : !ordinary.isEmpty() ? ordinary : legal, view),
        "확인되지 않은 사이드 점수카드의 도박성 선취를 피합니다.");
  }

  private static Optional<PlayDecision> liveTrumpReturnAgainstJoker(
      View view, PlayFacts facts, List<Action> ordinary) {
    var history = view.context().history();
    var trump = view.contract().trump();
    if (trump == Trump.NO_TRUMP || history.size() < 2
        || facts.locations().possibleHolders(Joker.INSTANCE).stream().noneMatch(seat ->
            !facts.teams().isAlly(seat))) return Optional.empty();
    var last = history.get(history.size() - 1);
    var led = last.cards().get(0).action();
    if (!last.winner().equals(view.self())
        || !(last.leader().equals(view.self()) || last.leader().equals(view.context().declarer()))
        || !trump.matches(Rules.conditionsFor(trump, last.number(), led).leadSuit())) {
      return Optional.empty();
    }
    return FriendReturnPlan.choose(view, facts, ordinary)
        .map(d -> new PlayDecision(d.action(), "야당 조커가 남은 기루 회수는 불확실한 사이드보다 높은 기루 반환을 먼저 합니다.", true));
  }

  private static boolean needsJokerToKeepPointTrumps(
      View view, PlayFacts facts, List<Action> ordinary, List<Action> trumps, Action highest) {
    // 0점 기루가 없고 일반 반환이 선을 보장하지 않을 때, 조커로 선을 유지하면
    // 점수 기루를 남기면서 사이드 탑을 이어 낼 선택이 생깁니다.
    return trumps.stream().allMatch(action -> action.card().points() > 0)
        && facts.board().planAfter(view, highest).leadProspect()
            != BoardInference.LeadProspect.OWN_SIDE
        && ordinary.stream()
            .anyMatch(
                action -> {
                  var suit = ((StandardCard) action.card()).suit();
                  return !view.contract().trump().matches(suit)
                      && facts.isSuitTop(action.card())
                      && FriendReturnSafety.allows(suit, view, facts);
                });
  }

  /** 기존 선출 후보가 모두 소진된 뒤에만 일반 카드로 선을 넘길 경로를 한 번 더 확인합니다. */
  private static Optional<Action> returnBeforeJoker(
      View view, PlayFacts facts, List<Action> ordinary, Action joker, Optional<Suit> sideRequest) {
    if (view.contract().trump() == Trump.NO_TRUMP
        || leadsTrump(joker, view)
        || view.trickNumber().value() + 1 >= TrickNumber.LAST
        || sideRequest.isEmpty()
        || ordinary.isEmpty()
        || facts.cards().outsideCards().contains(Rules.mighty(view.contract().trump()))) {
      return Optional.empty();
    }
    var history = view.context().history();
    var last = history.get(history.size() - 1);
    var declarer = view.context().declarer();
    var lastLead =
        Rules.conditionsFor(view.contract().trump(), last.number(), last.cards().get(0).action());
    // 직전 주공이 직접 요청한 문양에는 현재 조커 반환 의도를 유지합니다.
    if (last.leader().equals(declarer) && lastLead.leadSuit() == sideRequest.get()) {
      return Optional.empty();
    }
    if (facts.cards().trumps().outside().stream()
        .anyMatch(
            card ->
                facts.locations().possibleHolders(card).stream()
                    .anyMatch(seat -> !facts.teams().isAlly(seat)))) {
      return Optional.empty();
    }
    var choices =
        ordinary.stream()
            .filter(
                action -> {
                  var card = (StandardCard) action.card();
                  return !view.contract().trump().matches(card.suit())
                      && card.suit() != sideRequest.get()
                      && FriendReturnSafety.allows(card.suit(), view, facts)
                      && FriendSideCash.preservesSpecialCards(card.suit(), view, facts)
                      && declarerCanTakeReturn(card, view, facts);
                })
            .toList();
    return choices.isEmpty() ? Optional.empty() : Optional.of(PlaySupport.cheapest(choices, view));
  }

  private static boolean declarerCanTakeReturn(StandardCard lead, View view, PlayFacts facts) {
    var declarer = view.context().declarer();
    if (facts.cards().isVoid(declarer, lead.suit())) {
      return mighty.game.bidding.PublicContractHistory.suitOf(view.contract().trump())
          .filter(suit -> facts.locations().countRange(declarer, suit).minimum() > 0)
          .isPresent();
    }
    var outside = facts.cards().outsideCards(lead.suit());
    int rank = lead.rank().value();
    long possibleLower =
        outside.stream()
            .filter(card -> card.rank().value() < rank)
            .filter(card -> facts.locations().possibleHolders(card).contains(declarer))
            .count();
    // 바닥에 묻혔을 가능성까지 감안해 주공에게 더 높은 카드가 최소 한 장은 남아야 합니다.
    return facts.locations().countRange(declarer, lead.suit()).minimum() > possibleLower
        && outside.stream()
            .filter(card -> card.rank().value() > rank)
            .noneMatch(
                card ->
                    facts.locations().possibleHolders(card).stream()
                        .anyMatch(seat -> !facts.teams().isAlly(seat)));
  }

  private static boolean leadsTrump(Action action, View view) {
    return view.contract()
        .trump()
        .matches(
            Rules.conditionsFor(view.contract().trump(), view.trickNumber(), action).leadSuit());
  }

  private static boolean sideCanLead(Action action, View view, PlayFacts facts) {
    StandardCard card = (StandardCard) action.card();
    if (!facts.isSuitTop(card)) {
      return false;
    }
    if (view.contract().trump() == Trump.NO_TRUMP) {
      return true;
    }
    if (!JokerSuitPlan.enemiesMayHoldTrump(view, facts)) {
      return facts.isMasterLead(action);
    }
    var continuation = new TrickContinuation(view, facts);
    // 손에 든 장수 대신 적의 강제 추종·무문양·잔여 기루를 비교합니다.
    return !continuation.enemyRuffPossible(card.suit())
        || !continuation.enemyRuffRisk(card.suit()) && facts.isMasterLead(action);
  }

  private static PlayDecision decision(Action action, String reason) {
    return new PlayDecision(action, reason);
  }
  private static Optional<PlayDecision> returnDevelopedOpening(
      View view, PlayFacts facts, List<Action> ordinary) {
    if (view.contract().trump() != Trump.NO_TRUMP || view.context().history().size() != 1
        || !view.friendSelection().equals(new CardFriend(Joker.INSTANCE))
        || FriendSupportIntent.mightyRemovalRoute(view)) return Optional.empty();
    var first = view.context().history().get(0);
    if (!first.leader().equals(view.context().declarer())
        || !(first.cards().get(0).action().card() instanceof StandardCard lead)
        || lead.points() != 0 || FriendSupportIntent.disclosedPrimary(view)
            .filter(suit -> suit != lead.suit()).isPresent())
      return Optional.empty();
    var returning = ordinary.stream()
        .filter(a -> ((StandardCard) a.card()).suit() == lead.suit()).toList();
    if (returning.isEmpty()) return Optional.empty();
    var high = PlaySupport.highest(returning);
    long spent = first.cards().stream().filter(p -> p.action().card() instanceof StandardCard c
        && c.suit() == lead.suit() && c.points() > 0 && !c.equals(Rules.mighty(Trump.NO_TRUMP))
        && c.rank().value() > ((StandardCard) high.card()).rank().value()).count();
    if (spent < 2) return Optional.empty();
    if (!FriendReturnSafety.allows(lead.suit(), view, facts)
        && (high.card().points() > 0 || view.hand().contains(Rules.mighty(Trump.NO_TRUMP))))
      return Optional.empty();
    return Optional.of(decision(high, "초구의 상위 카드가 여러 장 빠져 같은 문양을 돌리고 조커를 보존합니다."));
  }
}
