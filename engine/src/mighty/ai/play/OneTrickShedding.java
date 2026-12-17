package mighty.ai.play;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.ai.analysis.HoldingControl;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DeclarerInfo;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** Cash one secured extra trick; never hand the actual declarer holding to the friend. */
final class OneTrickShedding {
  private static final Trump NT = Trump.NO_TRUMP;
  private OneTrickShedding() {}

  static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> legal) {
    if (view.contract().trump() != NT || view.contract().points() < 15
        || !view.friendSelection().equals(new CardFriend(Joker.INSTANCE))) return Optional.empty();
    var history = view.context().history();
    if (history.isEmpty() || history.size() > 2) return Optional.empty();
    var declarer = view.context().declarer();
    var first = history.get(0);
    if (!first.leader().equals(declarer) || !first.winner().equals(declarer)
        || !first.cards().get(0).action().card().equals(Rules.mighty(NT))) return Optional.empty();

    if (history.size() == 1) {
      if (view.role() != Role.FRIEND || view.trick().isEmpty()
          || !view.trick().get(0).seat().equals(declarer)) return Optional.empty();
      var entry = lowEntry(view.trick().get(0));
      if (entry.isEmpty() || view.hand().stream().noneMatch(card ->
          card instanceof StandardCard top && top.suit() == entry.get().suit() && facts.isSuitTop(top)))
        return Optional.empty();
      var winner = facts.currentWinner().orElseThrow();
      if (facts.allyWinning() && facts.isSecured(winner)) return Optional.empty();
      // Do not spend Joker when an ordinary card can both take and leave another top.
      for (var action : legal) {
        if (!(action instanceof StandardPlay ordinary) || !facts.winningActions().contains(action)
            || !facts.isSecured(new PublicPlay(view.self(), action))) continue;
        var topRemains = view.hand().stream().anyMatch(c -> !c.equals(ordinary.card())
            && c instanceof StandardCard top && top.suit() == entry.get().suit()
            && facts.cards().outsideCards().stream().noneMatch(other -> other instanceof StandardCard out
                && out.suit() == top.suit() && out.rank().value() > top.rank().value()));
        if (topRemains) return Optional.of(new PlayDecision(action, "1구 해줘: 일반 카드로 받고 탑을 남깁니다.", true));
      }
      return legal.stream().filter(a -> a.card() == Joker.INSTANCE)
          .filter(a -> facts.winningActions().contains(a) && facts.isSecured(new PublicPlay(view.self(), a)))
          .findFirst().map(a -> new PlayDecision(a, "1구 해줘: 조커로 받고 같은 문양의 탑을 남깁니다.", true));
    }

    var request = history.get(1);
    if (!request.leader().equals(declarer) || request.winner().equals(declarer)
        || request.cards().stream().noneMatch(p -> p.seat().equals(request.winner())
            && p.action().card() == Joker.INSTANCE)) return Optional.empty();
    var entry = lowEntry(request.cards().get(0));
    if (entry.isEmpty()) return Optional.empty();
    var suit = entry.get().suit();

    if (view.role() == Role.FRIEND && view.self().equals(request.winner()) && view.trick().isEmpty()) {
      // The standard top is secure after the two specials have been spent. The
      // friend need not know whether the declarer actually has another follower.
      return legal.stream().filter(a -> a instanceof StandardPlay top && !top.call()
          && top.card().suit() == suit && facts.isSuitTop(top.card()))
          .max(Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()))
          .map(a -> new PlayDecision(a, "1구 해줘: 먼저 같은 문양의 확실한 탑을 냅니다.", true));
    }
    if (view.role() != Role.DECLARER || !(view.privateInfo() instanceof DeclarerInfo info)
        || view.trick().isEmpty() || !view.trick().get(0).seat().equals(request.winner())
        || !(view.trick().get(0).action() instanceof StandardPlay lead) || lead.call()
        || lead.card().suit() != suit || view.hand().stream().anyMatch(c ->
            c instanceof StandardCard follower && follower.suit() == suit)) return Optional.empty();
    var winner = facts.currentWinner().orElseThrow();
    if (!winner.seat().equals(request.winner()) || !facts.isSecured(winner)) return Optional.empty();

    var gone = new ArrayList<Card>(view.played());
    gone.addAll(info.discardedCards());
    for (var p : view.trick()) gone.add(p.action().card());
    var primary = java.util.Arrays.stream(Suit.values())
        .max(Comparator.comparingInt(s -> HoldingControl.analyze(view.hand(), gone, NT, s).length()))
        .orElseThrow();
    return legal.stream().filter(a -> a instanceof StandardPlay play && !play.call()
        && play.card().suit() != primary && !facts.isSuitTop(play.card()))
        .filter(a -> {
          var water = (StandardCard) a.card();
          var line = HoldingControl.analyze(view.hand(), gone, NT, water.suit());
          // Preserve the complete known top run, not just today's highest card.
          long higherHeld = view.hand().stream().filter(c -> c instanceof StandardCard other
              && other.suit() == water.suit() && other.rank().value() > water.rank().value()).count();
          return higherHeld >= line.topRun();
        })
        .max(Comparator.<Action>comparingInt(a -> a.card().points())
            .thenComparingInt(a -> ((StandardCard) a.card()).rank().value()))
        .map(a -> new PlayDecision(a, "1구 해줘: 프렌드의 확정 승구에 사이드 물패를 버립니다.", true));
  }

  private static Optional<StandardCard> lowEntry(PublicPlay play) {
    if (!(play.action() instanceof StandardPlay low) || low.call()) return Optional.empty();
    var card = low.card();
    return card.points() == 0 && card.suit() != Rules.mighty(NT).suit() && !card.equals(Rules.gun(NT))
        ? Optional.of(card) : Optional.empty();
  }
}
