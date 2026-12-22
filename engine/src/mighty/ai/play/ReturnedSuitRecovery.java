package mighty.ai.play;

import java.util.List;
import java.util.Optional;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.action.JokerLead;
import mighty.game.action.StandardPlay;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** Extend an opening invitation only on the partner's actual return. */
final class ReturnedSuitRecovery {
  static final String OPTION = "mighty.experimental.returnedSuitRecovery";
  private ReturnedSuitRecovery() {}

  static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> legal) {
    if (!Boolean.getBoolean(OPTION) || view.role() != Role.DECLARER
        || view.contract().trump() != Trump.NO_TRUMP || !view.hand().contains(Joker.INSTANCE)
        || view.hand().size() < 4 || (!view.trick().isEmpty() && facts.conditions().jokerCalled())) return Optional.empty();
    var history = view.context().history();
    if (history.isEmpty()) return Optional.empty();
    var first = history.get(0);
    if (!first.leader().equals(view.self()) || first.winner().equals(view.self())
        || !facts.teams().isAlly(first.winner())
        || !(first.cards().get(0).action() instanceof StandardPlay lead)
        || lead.card().points() != 0 || lead.call()) return Optional.empty();
    var suit = lead.card().suit();
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (suit == mighty.suit()) return Optional.empty();
    var held = SuitDevelopment.analyze(view, facts, suit).held();
    if (held.size() < 2) return Optional.empty();
    var top = held.get(0);
    if (!view.trick().isEmpty()) {
      if (!view.hand().contains(mighty) || top.rank() != Rank.ACE || held.size() < 3
          || !view.trick().get(0).seat().equals(first.winner())
          || facts.conditions().leadSuit() != suit || facts.isAllyTrickSecured()
          || history.stream().anyMatch(t -> !t.winner().equals(first.winner()))
          || !threat(facts, held.get(1))) return Optional.empty();
      return legal.stream().filter(a -> a.card().equals(mighty) && facts.winningActions().contains(a)
          && facts.isSecured(new PublicPlay(view.self(), a))).findFirst()
          .map(a -> new PlayDecision(a, "Recover the returned suit with Mighty, retaining its Ace.", true));
    }
    int i = history.size() - 1;
    var last = history.get(i);
    boolean cashed = last.leader().equals(view.self()) && last.winner().equals(view.self())
        && last.cards().get(0).action().card() instanceof StandardCard ace
        && ace.rank() == Rank.ACE && ace.suit() == suit;
    if (cashed) i--;
    if (i < 1) return Optional.empty();
    var recovery = history.get(i);
    if (history.subList(0, i).stream().anyMatch(t -> !t.winner().equals(first.winner()))
        || !recovery.leader().equals(first.winner()) || !recovery.winner().equals(view.self())
        || !(recovery.cards().get(0).action() instanceof StandardPlay returned)
        || returned.card().suit() != suit
        || recovery.cards().stream().noneMatch(p -> p.seat().equals(view.self())
            && p.action().card().equals(mighty))) return Optional.empty();
    if (!cashed && top.rank() != Rank.ACE) return Optional.empty();
    if (cashed && threat(facts, top)) {
      return legal.stream().filter(a -> a instanceof JokerLead j && j.declaredSuit() == suit)
          .findFirst().map(a -> new PlayDecision(a, "An opposing blocker can still survive the Ace.", true));
    }
    if (facts.cards().outsideCards(suit).stream().anyMatch(c -> c.rank().value() > top.rank().value()))
      return Optional.empty();
    return legal.stream().filter(a -> a instanceof StandardPlay p && !p.call() && p.card().equals(top))
        .findFirst().map(a -> new PlayDecision(a, "Cash the established suit and retain Joker.", true));
  }

  private static boolean threat(PlayFacts facts, StandardCard top) {
    return facts.cards().outsideCards(top.suit()).stream().anyMatch(c ->
        c.rank().value() > top.rank().value() && facts.locations().possibleHolders(c).stream()
            .anyMatch(seat -> !facts.teams().isAlly(seat)));
  }
}
