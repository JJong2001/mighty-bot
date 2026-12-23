package mighty.ai.preparation;

import java.util.*;
import mighty.ai.analysis.HoldingControl;
import mighty.ai.bidding.BiddingHand;
import mighty.ai.planning.HighNoTrumpPlan;
import mighty.ai.planning.NoTrumpOpeningPlan;
import mighty.ai.planning.NoTrumpOpeningPlanner;
import mighty.ai.planning.NoTrumpPlanner;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.observation.*;
import mighty.model.*;

/** 확정한 준비 계획을 실제 판과 가상 대국에서 같은 공약 공개 순서로 변환합니다. */
public final class PreparationDeclarations {

  private PreparationDeclarations() {}

  static Optional<HighNoTrumpPlan> highRoute(BiddingHand hand, Bid awarded) {
    if (awarded.points() != 16 && awarded.points() != 17) {
      return Optional.empty();
    }
    return HighNoTrumpPlan.find(hand)
        .filter(
            plan ->
                awarded.trump() == Trump.NO_TRUMP
                    || (awarded.points() == 16
                        && awarded.trump() == plan.suited()
                        && plan.hasTwoSources(hand)));
  }

  public static List<Bid> discardDeclarations(
      DiscardView view, Bid awarded, List<Bid> history, PreparationPlan plan) {
    if (plan.publicReturn().isPresent()) {
      if (mighty.ai.PersonalStrategyDefaults.enabled(OrderedFullReturnDeclarations.PROPERTY)) {
        var kept = new ArrayList<>(view.hand());
        kept.removeAll(plan.discarded());
        var ordered = OrderedFullReturnDeclarations.forPlan(
            kept, plan.discarded(), awarded, view.contract(), history, GamePhase.DISCARD, plan);
        if (ordered.isPresent()) return ordered.orElseThrow();
      }
      var signal = new Bid(Bid.MAX_POINTS, Trump.valueOf(plan.publicReturn().orElseThrow().name()));
      var current = view.contract();
      var full = new Bid(Bid.MAX_POINTS, Trump.NO_TRUMP);
      if (!plan.contract().equals(full)
          || !ContractChangeRules.canChange(awarded, current, signal, GamePhase.DISCARD)
          || !ContractChangeRules.canChange(awarded, signal, full, GamePhase.DISCARD)) {
        throw new IllegalArgumentException("Invalid public return declaration");
      }
      if (current.equals(full)
          && PublicContractHistory.fullNoTrumpReturns(history).stream()
              .findFirst().filter(plan.publicReturn().orElseThrow()::equals).isPresent()) return List.of();
      return current.equals(signal) ? List.of(full) : List.of(signal, full);
    }
    if (plan.contract().equals(new Bid(Bid.MAX_POINTS, Trump.NO_TRUMP))) {
      var kept = new ArrayList<>(view.hand());
      kept.removeAll(plan.discarded());
      var ordered = OrderedFullReturnDeclarations.forPlan(
          kept, plan.discarded(), awarded, view.contract(), history, GamePhase.DISCARD, plan);
      if (ordered.isPresent()) return ordered.orElseThrow();
      var hand = BiddingHand.from(kept);
      var opening = NoTrumpOpeningPlanner.plan(
          hand, plan.discarded(), plan.friend(), Bid.MAX_POINTS, history);
      if (opening.purpose() == NoTrumpOpeningPlan.Purpose.MIGHTY_HANDOFF) {
        return handoffDeclarations(
            kept, plan.discarded(), opening, awarded, view.contract(), history, GamePhase.DISCARD);
      }
      var primary = NoTrumpPlanner.signallingSuit(hand);
      if (opening.purpose() == NoTrumpOpeningPlan.Purpose.REQUEST_FRIEND
          && opening.connectionBeforeRun()
          && opening.opening().filter(card -> card.suit() != primary).isPresent()) {
        var signal = new Bid(Bid.MAX_POINTS, Trump.valueOf(primary.name()));
        if (!view.contract().equals(signal)
            && ContractChangeRules.canChange(awarded, view.contract(), signal, GamePhase.DISCARD)
            && ContractChangeRules.canChange(awarded, signal, plan.contract(), GamePhase.DISCARD)) {
          return List.of(signal, plan.contract());
        }
      }
      if (highRoute(hand, awarded).filter(route -> route.canRun(hand)).isPresent()) {
        var exposed =
            new FriendView(
                view.self(), view.contract(), kept, plan.discarded(), history, view.auction());
        return declarationSequence(exposed, awarded, history, plan.contract());
      }
    }
    return plan.contract().equals(view.contract()) ? List.of() : List.of(plan.contract());
  }

  /** An explicit return request was already published before burying. */
  public static List<Bid> declarationSequence(
      FriendView view, Bid awarded, List<Bid> history, PreparationPlan plan) {
    if (mighty.ai.PersonalStrategyDefaults.enabled(OrderedFullReturnDeclarations.PROPERTY)) {
      var ordered = OrderedFullReturnDeclarations.forPlan(
          view.hand(), view.discardedCards(), awarded, view.contract(), history, GamePhase.FRIEND, plan);
      if (ordered.isPresent()) return ordered.orElseThrow();
    }
    return plan.publicReturn().isPresent() ? List.of()
        : declarationSequence(view, awarded, history, plan.contract(), Optional.of(plan.friend()));
  }

  static List<Bid> declarationSequence(
      FriendView view, Bid awarded, List<Bid> history, Bid selected) {
    return declarationSequence(view, awarded, history, selected, Optional.empty());
  }

  /** 명시적으로 프렌드를 비교하는 대국은 그 후보를 기준으로 반환을 공개합니다. */
  public static List<Bid> declarationSequence(
      FriendView view, Bid awarded, List<Bid> history, Bid selected,
      Optional<mighty.game.friend.FriendSelection> candidateFriend) {
    if (selected.points() == Bid.MAX_POINTS && selected.trump() == Trump.NO_TRUMP) {
      BiddingHand hand = BiddingHand.from(view.hand());
      var route = highRoute(hand, awarded).filter(plan -> plan.canRun(hand));
      if (route.isPresent()) {
        Suit primary = Suit.valueOf(route.get().suited().name());
        if (history.contains(new Bid(18, route.get().suited()))) {
          return fullDeclarations(awarded, view.contract(), history, GamePhase.FRIEND, primary,
              hand.holding(Suit.SPADE).size() >= 5 && primary != Suit.SPADE
                  ? Optional.of(Suit.SPADE) : Optional.empty());
        }
        var signals = new ArrayList<Bid>();
        if (hand.holding(Suit.SPADE).size() >= 5) {
          signals.add(new Bid(20, Trump.SPADE));
        }
        signals.add(new Bid(20, route.get().suited()));
        signals.add(selected);
        if (history.size() >= signals.size()
            && history.subList(history.size() - signals.size(), history.size()).equals(signals)) {
          return List.of();
        }
        return List.copyOf(signals);
      }
      var selection =
          candidateFriend.orElseGet(
              () -> new RuleFriendPolicy().choose(
                  new FriendView(
                      view.self(), selected, view.hand(), view.discardedCards(), history, view.auction())));
      var opening =
          NoTrumpOpeningPlanner.plan(
              hand, view.discardedCards(), selection, selected.points(), history);
      if (opening.purpose() == NoTrumpOpeningPlan.Purpose.MIGHTY_HANDOFF) {
        return handoffDeclarations(
            view.hand(), view.discardedCards(), opening, awarded, view.contract(), history,
            GamePhase.FRIEND);
      }
      Suit primary =
          opening
              .returnSuit()
              .orElseGet(() -> mighty.ai.planning.NoTrumpPlanner.signallingSuit(hand));
      Trump signal =
          Arrays.stream(Trump.values()).filter(t -> t.matches(primary)).findFirst().orElseThrow();
      Bid signalBid = new Bid(Bid.MAX_POINTS, signal);
      if (history.contains(new Bid(18, signal))) {
        return fullDeclarations(
            awarded, view.contract(), history, GamePhase.FRIEND, primary, Optional.empty());
      }
      if (!PublicContractHistory.latestSuit(history).filter(primary::equals).isPresent()
          && ContractChangeRules.canChange(awarded, view.contract(), signalBid, GamePhase.FRIEND)
          && ContractChangeRules.canChange(awarded, signalBid, selected, GamePhase.FRIEND)) {
        return List.of(signalBid, selected);
      }
    }
    return selected.equals(view.contract()) ? List.of() : List.of(selected);
  }

  private static List<Bid> handoffDeclarations(
      List<Card> kept, List<Card> buried, NoTrumpOpeningPlan opening, Bid awarded, Bid current,
      List<Bid> history, GamePhase phase) {
    Suit primary = opening.returnSuit().orElseThrow();
    var ordered = OrderedFullReturnDeclarations.forRoute(
        kept, buried, opening.opening().stream().toList(), awarded, current, history, phase, primary);
    if (ordered.isPresent()) return ordered.orElseThrow();
    // 첫 호출로 지운 문양은 예비로 삼지 않고, 따로 선을 회수할 수 있는 탑을 공개합니다.
    var fallback = Arrays.stream(Suit.values())
        .filter(suit -> suit != primary && suit != opening.opening().orElseThrow().suit())
        .map(suit -> Map.entry(suit,
            HoldingControl.analyze(kept, buried, Trump.NO_TRUMP, suit).topRun()))
        .filter(entry -> entry.getValue() > 0)
        .max(Map.Entry.comparingByValue())
        .map(Map.Entry::getKey);
    return fullDeclarations(awarded, current, history, phase, primary, fallback);
  }

  private static List<Bid> fullDeclarations(
      Bid awarded, Bid current, List<Bid> history, GamePhase phase, Suit primary,
      Optional<Suit> fallback) {
    var full = new Bid(Bid.MAX_POINTS, Trump.NO_TRUMP);
    var published = PublicContractHistory.fullNoTrumpReturns(history);
    if (current.equals(full) && !published.isEmpty() && published.get(0) == primary) {
      return List.of();
    }
    Trump main = Trump.valueOf(primary.name());
    var first = new Bid(18, main);
    var signal = new Bid(Bid.MAX_POINTS, main);
    var signals = new ArrayList<Bid>();
    // 바닥을 본 뒤 풀노 확정이 끝난 패에서만 합법적인 중간 선언을 사용합니다.
    if (!current.equals(first) && ContractChangeRules.canChange(awarded, current, first, phase)) {
      signals.add(first);
      current = first;
    }
    if (!ContractChangeRules.canChange(awarded, current, signal, phase)) {
      return current.equals(full) ? List.of() : List.of(full);
    }
    if (!current.equals(signal)) {
      signals.add(signal);
    }
    if (history.contains(first) || signals.contains(first)) {
      fallback.map(suit -> new Bid(Bid.MAX_POINTS, Trump.valueOf(suit.name())))
          .ifPresent(signals::add);
    }
    signals.add(full);
    return List.copyOf(signals);
  }
}
