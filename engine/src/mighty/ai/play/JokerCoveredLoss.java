package mighty.ai.play;

import java.util.List;
import mighty.ai.PersonalStrategyDefaults;
import java.util.Optional;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.observation.View;
import mighty.game.round.RoundResult;
import mighty.game.rule.Rules;
import mighty.model.*;

/** Resolve a singleton while Joker still covers a return, then shed the
 * remaining loser if partner wins and offers a free discard. */
final class JokerCoveredLoss {
  static final String LEAD = PersonalStrategyDefaults.COVERED_SINGLETON;
  static final String SHED = PersonalStrategyDefaults.SHED_ON_RETURN;
  private JokerCoveredLoss() {}

  static Optional<PlayDecision> choose(View v, PlayFacts facts, List<Action> legal) {
    boolean lead = v.trick().isEmpty();
    if (!PersonalStrategyDefaults.enabled(lead ? LEAD : SHED) || v.role() != Role.DECLARER
        || v.contract().trump() != Trump.NO_TRUMP || v.contract().points() >= 20
        || v.hand().size() < 4 || !v.hand().contains(Joker.INSTANCE)
        || !v.publicCardHistory().hasBeenPlayed(Rules.mighty(Trump.NO_TRUMP))
        || facts.teams().friendSeat().isEmpty()) return Optional.empty();
    var gun = Rules.gun(Trump.NO_TRUMP);
    if (facts.cards().outsideCards().contains(gun)) return Optional.empty();
    var normal = v.hand().stream().filter(StandardCard.class::isInstance)
        .map(StandardCard.class::cast).toList();
    var loose = normal.stream().filter(c -> !facts.isSuitTop(c)).toList();
    if (loose.size() != (lead ? 2 : 1) || loose.stream().anyMatch(c -> c.points() > 0))
      return Optional.empty();
    int budget = RoundResult.TOTAL_CARD_POINTS - v.contract().points()
        - v.context().history().stream().filter(t -> !facts.teams().isAlly(t.winner()))
            .mapToInt(t -> t.points()).sum();
    StandardCard target;
    if (lead) {
      // The second loose card needs its own top cover and is not guaranteed
      // to promote. Do not spend a reduced loss budget on this attempt.
      if (budget < 4 || v.hand().size() < 6 || !normal.contains(gun)
          || !loose.contains(gun) || normal.stream().filter(c -> c.suit()==gun.suit()).count()!=1)
        return Optional.empty();
      var other = loose.stream().filter(c -> !c.equals(gun)).findFirst().orElseThrow();
      if (normal.stream().noneMatch(c -> c.suit()==other.suit() && facts.isSuitTop(c)))
        return Optional.empty();
      target = gun;
    } else {
      var first = v.trick().get(0);
      if (!facts.teams().isAlly(first.seat()) || !(first.action() instanceof StandardPlay p)
          || p.call() || p.card().points() > 0
          || normal.stream().anyMatch(c -> c.suit() == p.card().suit())
          || !v.publicCardHistory().hasBeenPlayed(gun)
          || facts.trickPoints() + facts.remainingSeats().stream().filter(s -> !s.equals(v.self())).count() > budget)
        return Optional.empty();
      target = loose.get(0);
    }
    return legal.stream().filter(a -> a instanceof StandardPlay p && !p.call() && p.card().equals(target))
        .findFirst().map(a -> new PlayDecision(a, lead ? "Lead the singleton without calling Joker."
            : "Shed the last loser and keep Joker for re-entry.", true));
  }
}
