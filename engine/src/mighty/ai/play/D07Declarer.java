package mighty.ai.play;

import java.util.Comparator;
import java.util.List;
import mighty.game.Role;
import mighty.game.TrickNumber;
import mighty.game.action.Action;
import mighty.game.action.JokerLead;
import mighty.game.action.StandardPlay;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** Conservative declarer-side resource comparison; neither branch simulates hidden hands. */
final class D07Declarer {
  static final String OPTION = "mighty.experimental.declarerJokerManagement";

  private D07Declarer() {}

  static PlayDecision adjust(View view, PlayFacts facts, List<Action> legal, PlayDecision original) {
    if (!Boolean.getBoolean(OPTION) || view.role() != Role.DECLARER
        || view.trickNumber().isFirst() || view.trickNumber().isLast()
        || !view.hand().contains(Joker.INSTANCE)
        || !view.trick().isEmpty() && facts.conditions().jokerCalled()) return original;

    // This is an outcome comparison, not a trump-last heuristic. It also
    // works when the one ordinary card is the Mighty or an established side.
    if (view.hand().size() == 2 && original.action().card() != Joker.INSTANCE) {
      var winner = view.hand().stream().filter(StandardCard.class::isInstance)
          .map(StandardCard.class::cast).findFirst().orElseThrow();
      if (!safeLastLead(view, facts, winner)) return original;
      var joker = legal.stream().filter(a -> a.card() == Joker.INSTANCE)
          .filter(a -> secureTurn(view, facts, a))
          .min(Comparator.comparingInt(a -> a instanceof JokerLead j && j.declaredSuit() == winner.suit() ? 0 : 1));
      if (joker.isPresent()) return new PlayDecision(joker.get(),
          "D07-A: 9구는 조커로 확보하고, 남긴 확정 일반 승구로 마지막 구를 가져갑니다.", true);
    }

    if (original.action().card() != Joker.INSTANCE || view.contract().trump() != Trump.NO_TRUMP
        || view.hand().size() <= 2 || !secureTurn(view, facts, original.action())) return original;

    // Do not spend a working Joker route just to save the card. On lead,
    // replace it only if the intended suit no longer has any blocker.
    if (original.action() instanceof JokerLead lead && !fullyPromoted(view, facts, lead.declaredSuit())) {
      return original;
    }
    // At least one concrete later use (run development, or getting through an
    // extra trick between secure tops). Keep Mighty separate from Joker value.
    return legal.stream().filter(a -> a instanceof StandardPlay p && !p.call()
            && !p.card().equals(Rules.mighty(view.contract().trump())))
        .filter(a -> !(original.action() instanceof JokerLead lead)
            || ((StandardPlay)a).card().suit() == lead.declaredSuit())
        .filter(a -> secureTurn(view, facts, a))
        .filter(a -> futureUse(view, facts, (StandardPlay)a))
        .min(Comparator.comparingInt(a -> ((StandardPlay)a).card().rank().value()))
        .<PlayDecision>map(a -> new PlayDecision(a,
            "D07-A: 같은 선 회수를 일반 카드로 확보하고, 후속 승격·회수에 쓸 조커를 남깁니다.", true))
        .orElse(original);
  }

  private static boolean secureTurn(View v, PlayFacts facts, Action a) {
    return v.trick().isEmpty() ? facts.isMasterLead(a)
        : facts.winningActions().contains(a) && facts.isSecured(new PublicPlay(v.self(), a));
  }

  private static boolean safeLastLead(View v, PlayFacts facts, StandardCard card) {
    var conditions = Rules.conditionsFor(v.contract().trump(),
        new TrickNumber(TrickNumber.LAST), new StandardPlay(card, false));
    return facts.cards().outsideCards().stream()
        .noneMatch(c -> Rules.strength(c, conditions) > Rules.strength(card, conditions));
  }

  private static boolean fullyPromoted(View v, PlayFacts facts, Suit suit) {
    var tail = ordinary(v, suit);
    return tail.size() >= 2 && facts.cards().outsideCards(suit).stream()
        .filter(c -> !c.equals(Rules.mighty(v.contract().trump())))
        .noneMatch(c -> c.rank().value() > tail.stream().mapToInt(t -> t.rank().value()).min().orElseThrow());
  }

  private static List<StandardCard> ordinary(View v, Suit suit) {
    return v.hand().stream().filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
        .filter(c -> c.suit() == suit && !c.equals(Rules.mighty(v.contract().trump()))).toList();
  }

  private static boolean futureUse(View v, PlayFacts facts, StandardPlay current) {
    if (facts.cards().outsideCards().contains(Rules.mighty(v.contract().trump()))) return false;
    for (var suit : Suit.values()) {
      var held = ordinary(v,suit).stream().filter(c -> !c.equals(current.card())).toList();
      if (held.size() < 2 || suit == current.card().suit()) continue;
      int top = held.stream().mapToInt(c -> c.rank().value()).max().orElseThrow();
      long blockers = facts.cards().outsideCards(suit).stream()
          .filter(c -> c.rank().value() > top && !c.equals(Rules.mighty(v.contract().trump()))).count();
      if (blockers == 1 && v.hand().contains(Rules.mighty(v.contract().trump()))) return true;
    }
    return v.hand().stream().filter(c -> c instanceof StandardCard && !c.equals(current.card()))
        .map(c -> (StandardCard)c).anyMatch(c -> safeLastLead(v, facts, c));
  }
}
