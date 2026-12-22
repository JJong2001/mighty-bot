package mighty.ai.play.friend;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import mighty.ai.PersonalStrategyDefaults;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.PlaySupport;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.friend.CardFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicTrick;
import mighty.model.Joker;
import mighty.model.Rank;
import mighty.model.Trump;

/** F01: wait for declarer's public call when the opening lead was lost to the opposition. */
public final class TrumpJokerFriendHandoff {
  private TrumpJokerFriendHandoff() {}

  public static PlayDecision apply(View view, PlayFacts facts, Supplier<PlayDecision> baseline) {
    var history = view.context().history();
    if (!PersonalStrategyDefaults.enabled(PersonalStrategyDefaults.F01)
        || view.role() != Role.FRIEND || view.contract().trump() == Trump.NO_TRUMP
        || !(view.friendSelection() instanceof CardFriend friend) || friend.card() != Joker.INSTANCE
        || history.isEmpty()) return baseline.get();
    var declarer = view.context().declarer();
    var opening = history.get(0);
    if (!opening.leader().equals(declarer) || facts.teams().isAlly(opening.winner()))
      return baseline.get();

    var raw = facts.legalActions();
    if (!view.hand().contains(Joker.INSTANCE)) {
      return returnAfterCall(view, facts, raw).orElseGet(baseline);
    }
    // A real call of the Joker and the final effective trick keep their ordinary rule/expiry path.
    if (view.trickNumber().value() >= 9
        || !view.trick().isEmpty() && facts.conditions().jokerCalled()) return baseline.get();

    boolean recovered = history.stream().anyMatch(trick -> trick.winner().equals(declarer));
    if (recovered && isRequest(view, facts)) {
      var joker = facts.winningActions().stream().filter(a -> a.card() == Joker.INSTANCE).findFirst();
      if (joker.isPresent())
        return new PlayDecision(joker.get(), "F01: answer the declarer's public lead with the Joker.", true);
    }

    var original = baseline.get();
    if (original.action().card() != Joker.INSTANCE) return original;
    var alternatives = raw.stream().filter(a -> a.card() != Joker.INSTANCE).toList();
    if (alternatives.isEmpty()) return original;
    var ordinary = new FriendStrategy().choose(view, facts, alternatives).action();
    if (!alternatives.contains(ordinary)) ordinary = PlaySupport.cheapest(alternatives, view);
    return new PlayDecision(ordinary, "F01: save the Joker until the declarer's lead asks for help.", true);
  }

  private static boolean isRequest(View view, PlayFacts facts) {
    if (view.trick().isEmpty()) return false;
    var lead = view.trick().get(0);
    if (!lead.seat().equals(view.context().declarer())
        || !(lead.action() instanceof StandardPlay play) || play.call()) return false;
    var card = play.card();
    if (card.equals(Rules.mighty(view.contract().trump()))) return false;
    // Honor cashing and a publicly locked winner are not calls. A low trump
    // or sub-top side lead is a call when the declarer has not locked the trick.
    if (facts.isSuitTop(card) && card.rank().value() >= Rank.JACK.value()) return false;
    return !facts.currentWinner().filter(winner -> winner.seat().equals(lead.seat()))
        .filter(facts::isSecured).isPresent();
  }

  private static Optional<PlayDecision> returnAfterCall(View view, PlayFacts facts, List<Action> raw) {
    if (!view.trick().isEmpty()) return Optional.empty();
    var history = view.context().history();
    var declarer = view.context().declarer();
    if (facts.cards().isVoid(declarer, mighty.game.bidding.PublicContractHistory
        .suitOf(view.contract().trump()).orElseThrow())) return Optional.empty();
    // Limit the return instruction to our uninterrupted lead after revealing in reply
    // to the declarer, not a later, unrelated win or a forced opponent Joker call.
    PublicTrick entry = null;
    for (int i = history.size() - 1; i >= 0; i--) {
      var trick = history.get(i);
      if (!trick.winner().equals(view.self())) break;
      if (trick.leader().equals(declarer) && playedJoker(trick, view)
          && !Rules.conditionsFor(view.contract().trump(), trick.number(),
              trick.cards().get(0).action()).jokerCalled()) {
        entry = trick;
        break;
      }
      if (!trick.leader().equals(view.self())) break;
    }
    if (entry == null) return Optional.empty();
    var trumps = PlaySupport.ordinary(raw, view).stream()
        .filter(a -> a instanceof StandardPlay play && !play.call()
            && view.contract().trump().matches(play.card().suit())).toList();
    if (trumps.isEmpty()) return Optional.empty();
    if (entry.equals(history.get(history.size() - 1))) {
      var cash = FriendSideCash.choose(view, facts, PlaySupport.ordinary(raw, view).stream()
          .filter(a -> a instanceof StandardPlay p && !p.call() && p.card().rank() == Rank.ACE)
          .toList());
      if (cash.isPresent()) return cash;
    }
    return Optional.of(new PlayDecision(PlaySupport.highest(trumps),
        "F01: return trump after taking the declarer's call.", true));
  }

  private static boolean playedJoker(PublicTrick trick, View view) {
    return trick.cards().stream().anyMatch(play -> play.seat().equals(view.self())
        && play.action().card() == Joker.INSTANCE);
  }
}
