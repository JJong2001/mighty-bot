package mighty.ai.play;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.action.JokerLead;
import mighty.game.action.StandardPlay;
import mighty.game.observation.View;
import mighty.game.round.RoundResult;
import mighty.game.rule.Rules;
import mighty.model.StandardCard;
import mighty.model.Joker;
import mighty.model.Suit;
import mighty.model.Trump;

/** Bounded ordinary NT development: demand the last high card rather than offer a cheap win. */
public final class NoTrumpMainPressure {
  private NoTrumpMainPressure() {}

  public static Optional<PlayDecision> prefer(
      View view, PlayFacts facts, List<Action> legal, PlayDecision proposed) {
    if (proposed.keepSelectedRank() || !(proposed.action() instanceof StandardPlay low)
        || low.call() || low.card().points() != 0 || low.card().equals(Rules.gun(Trump.NO_TRUMP))
        || facts.isSuitTop(low.card())) return Optional.empty();
    return pressure(view, facts, legal, low.card(), false);
  }

  /** A generic Joker sweep can be ducked when one possible holder has both external ranks. */
  public static Optional<PlayDecision> preferToGenericJoker(
      View view, PlayFacts facts, List<Action> legal, PlayDecision proposed) {
    return alternativeToGenericJoker(view, facts, legal, proposed, false);
  }

  /** On a possible Joker call, nomination does not decide the play; a matched trial must win. */
  static Optional<PlayDecision> considerAgainstRiskySweep(
      View view, PlayFacts facts, List<Action> legal, PlayDecision proposed) {
    if (proposed.purpose() != PlayDecision.Purpose.GENERIC_MAIN_SWEEP) return Optional.empty();
    return alternativeToGenericJoker(view, facts, legal, proposed, true);
  }

  private static Optional<PlayDecision> alternativeToGenericJoker(
      View view, PlayFacts facts, List<Action> legal, PlayDecision proposed, boolean withCallRisk) {
    if (proposed.keepSelectedRank() || !(proposed.action() instanceof JokerLead joker)
        || !legal.contains(joker) || view.trickNumber().value() > 8
        || !view.hand().contains(Joker.INSTANCE)
        || !view.played().contains(Rules.mighty(Trump.NO_TRUMP))) return Optional.empty();
    var gun = Rules.gun(Trump.NO_TRUMP);
    boolean callRisk = !view.hand().contains(gun) && !view.played().contains(gun)
        && !facts.locations().possibleHolders(gun).isEmpty();
    if (withCallRisk ? !callRisk || gun.suit() != joker.declaredSuit() : callRisk)
      return Optional.empty();
    return legal.stream().filter(a -> a instanceof StandardPlay lead && !lead.call()
        && lead.card().suit() == joker.declaredSuit() && lead.card().points() == 0)
        .map(a -> (StandardCard) a.card())
        .min(Comparator.comparingInt(c -> c.rank().value()))
        .flatMap(low -> pressure(view, facts, legal, low, true));
  }

  private static Optional<PlayDecision> pressure(
      View view, PlayFacts facts, List<Action> legal, StandardCard low, boolean reserveJoker) {
    if (view.role() != Role.DECLARER || view.contract().trump() != Trump.NO_TRUMP
        || !view.trick().isEmpty() || view.context().history().isEmpty()) return Optional.empty();
    Suit suit = low.suit();
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    var main = view.hand().stream().filter(StandardCard.class::isInstance)
        .map(StandardCard.class::cast).filter(c -> !c.equals(mighty) && c.suit() == suit)
        .sorted(Comparator.comparingInt((StandardCard c) -> c.rank().value()).reversed())
        .toList();
    if (main.size() < 3) return Optional.empty();
    for (var side : Suit.values()) {
      if (side != suit && view.hand().stream().filter(c ->
          c instanceof StandardCard ordinary && ordinary.suit() == side && !c.equals(mighty))
          .count() >= main.size()) return Optional.empty();
    }
    var high = main.get(0);
    // Do not put another point card at risk or silently turn pressure into a joker call.
    if (high.points() != 0 || high.equals(Rules.gun(Trump.NO_TRUMP))
        || high.rank().value() <= low.rank().value()) return Optional.empty();
    var external = facts.cards().outsideCards(suit).stream()
        .filter(c -> !c.equals(mighty) && !facts.locations().possibleHolders(c).isEmpty()).toList();
    var blockers = external.stream().filter(c -> greater(c, high)).toList();
    if (blockers.size() != 1 || facts.cards().isDesignatedFriendCard(blockers.get(0))
        || facts.locations().possibleHolders(blockers.get(0)).stream().allMatch(facts.teams()::isAlly))
      return Optional.empty();
    var blocker = blockers.get(0);
    // A cheaper cover can win the low lead while keeping the top outside.
    // Spending high is useful only when it leaves another promoted winner.
    boolean cheapEnemyCover = external.stream().anyMatch(c -> !c.equals(blocker)
        && (reserveJoker || greater(c, low)) && greater(main.get(1), c)
        && !facts.cards().isDesignatedFriendCard(c)
        && facts.locations().possibleHolders(c).stream().anyMatch(s -> !facts.teams().isAlly(s)
            && (!reserveJoker || facts.locations().possibleHolders(blocker).contains(s))));
    boolean promoted = external.stream().filter(c -> !c.equals(blocker))
        .noneMatch(c -> greater(c, main.get(1)));
    if (!cheapEnemyCover || !promoted) return Optional.empty();
    boolean recapture = reserveJoker || view.hand().contains(mighty) || legal.stream().anyMatch(a ->
        a instanceof StandardPlay side && !side.call() && side.card().suit() != suit
            && facts.isMasterLead(a));
    int knownLost = view.context().history().stream()
        .filter(t -> !t.winner().equals(view.self()) && !facts.teams().isAlly(t.winner()))
        .mapToInt(t -> Math.max(0, t.points())).sum();
    if (!recapture || RoundResult.TOTAL_CARD_POINTS - view.contract().points() - knownLost < 2)
      return Optional.empty();
    return legal.stream().filter(a -> a instanceof StandardPlay next && !next.call()
        && next.card().equals(high)).findFirst().map(a -> new PlayDecision(a,
            "낮게 내면 중간 카드에 선을 내주고 바깥 탑이 남습니다. 높은 물패로 탑의 응수를 요구해 다음 주력 승구를 만듭니다.",
            true));
  }

  private static boolean greater(StandardCard a, StandardCard b) {
    return a.rank().value() > b.rank().value();
  }
}
