package mighty.ai.play;

import mighty.ai.PersonalStrategyDefaults;

import java.util.List;
import java.util.Optional;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.action.JokerLead;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** Optional one-round no-trump long-suit unblock: recover with Mighty, then direct Joker. */
final class NoTrumpMightyJokerRotation {
  static final String OPTION = PersonalStrategyDefaults.D08_R2;

  private NoTrumpMightyJokerRotation() {}

  static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> legal) {
    if (!PersonalStrategyDefaults.enabled(OPTION) || view.role() != Role.DECLARER
        || view.contract().trump() != Trump.NO_TRUMP || !view.hand().contains(Joker.INSTANCE)
        || view.context().history().isEmpty()) return Optional.empty();
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    var previous = view.context().history().get(view.context().history().size() - 1);
    boolean onLead = view.trick().isEmpty();
    if (onLead) {
      if (!previous.winner().equals(view.self()) || previous.leader().equals(view.self())
          || previous.cards().stream().noneMatch(p -> p.seat().equals(view.self())
              && p.action().card().equals(mighty))) return Optional.empty();
    } else if (!view.hand().contains(mighty) || facts.conditions().jokerCalled()
        || facts.isAllyTrickSecured()
        || facts.winningActions().stream().filter(a -> a.card() instanceof StandardCard
            && !a.card().equals(mighty)).anyMatch(a -> facts.isSecured(new PublicPlay(view.self(), a)))
        || facts.winningActions().stream().noneMatch(a -> a.card().equals(Joker.INSTANCE))) {
      return Optional.empty();
    }

    // Count physical rounds, not individual honor likelihoods. A sole blocker
    // facing one round has at most one ordinary cover. Its holder can still
    // retain it, so this is a bounded promotion attempt, not a proven sweep.
    Suit target = null;
    int longest = 0;
    boolean tied = false;
    for (Suit suit : Suit.values()) {
      var held = SuitDevelopment.analyze(view, facts, suit).held();
      if (held.size() < 4 || held.size() <= view.hand().size() / 2) continue;
      var outside = facts.cards().outsideCards(suit).stream().filter(c -> !c.equals(mighty)).toList();
      int top = held.get(0).rank().value();
      int ordinaryBlockers = 0;
      boolean canBlock = false;
      for (var card : outside) {
        if (card.rank().value() <= top) continue;
        ordinaryBlockers++;
        canBlock |= facts.locations().possibleHolders(card).stream()
            .anyMatch(s -> !facts.teams().isAlly(s));
      }
      if (outside.size() > 2 || ordinaryBlockers != 1 || !canBlock) continue;
      if (held.size() > longest) {
        target = suit;
        longest = held.size();
        tied = false;
      } else if (held.size() == longest) tied = true;
    }
    if (target == null || tied) return Optional.empty();
    var suit = target;
    if (onLead) {
      return legal.stream().filter(a -> a instanceof JokerLead j && j.declaredSuit() == suit)
          .filter(a -> securedOpening(view, facts, a))
          .findFirst().map(a -> new PlayDecision(a, "D08-R2: direct Joker to the remaining long-suit blocker.", true));
    }
    var following = facts.conditions().leadSuit();
    if (following == suit) return Optional.empty();
    return legal.stream().filter(a -> a.card().equals(mighty) && facts.winningActions().contains(a))
        .filter(a -> facts.isSecured(new PublicPlay(view.self(), a)))
        .findFirst().map(a -> new PlayDecision(a, "D08-R2: recover with Mighty and retain Joker suit control.", true));
  }
  /** Revalidate the purpose of a proposed Joker lead after a recovery and cash. */
  static Optional<PlayDecision> preserveAfterPromotion(
      View view, PlayFacts facts, List<Action> legal, PlayDecision proposed) {
    if (!PersonalStrategyDefaults.enabled(OPTION) || view.role() != Role.DECLARER
        || view.contract().trump() != Trump.NO_TRUMP || !view.trick().isEmpty()
        || !(proposed.action() instanceof JokerLead joker)
        || view.trickNumber().isLast()) return Optional.empty();
    var history = view.context().history();
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    var suit = joker.declaredSuit();
    boolean recentlyRecovered = false;
    for (int i = history.size() - 1; i >= 0; i--) {
      var trick = history.get(i);
      if (!trick.winner().equals(view.self())) break;
      if (!trick.leader().equals(view.self())) {
        recentlyRecovered = trick.cards().stream().anyMatch(p -> p.seat().equals(view.self())
            && p.action().card().equals(mighty));
        break;
      }
      if (!(trick.cards().get(0).action().card() instanceof StandardCard c)
          || c.suit() != suit || c.equals(mighty)) break;
    }
    if (!recentlyRecovered) return Optional.empty();
    var main = SuitDevelopment.analyze(view, facts, suit);
    if (main.held().size() < 2 || !main.blockers().isEmpty()) return Optional.empty();
    var regularTop = main.held().get(0);
    return legal.stream().filter(a -> a instanceof mighty.game.action.StandardPlay p
            && !p.call() && p.card().equals(regularTop))
        .filter(a -> securedOpening(view, facts, a))
        .findFirst().map(a -> new PlayDecision(a,
            "D08-R2: the promoted suit has a secured ordinary cash; preserve Joker.", true));
  }
  // PlayFacts.isSecured models follow only. A lead has its own conditions.
  private static boolean securedOpening(View view, PlayFacts facts, Action opening) {
    var conditions = Rules.conditionsFor(view.contract().trump(), view.trickNumber(), opening);
    int strength = Rules.strength(opening.card(), conditions);
    return facts.cards().outsideCards().stream()
        .noneMatch(card -> Rules.strength(card, conditions) > strength);
  }
}
