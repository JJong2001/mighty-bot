package mighty.ai.play;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.friend.CardFriend;
import mighty.game.bidding.Bid;
import mighty.game.bidding.PublicContractHistory;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Trump;

/** Spend the less useful recovery card when a confirmed early return misses the main. */
final class NoTrumpFriendReturnRecovery {
  private NoTrumpFriendReturnRecovery() {}

  static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> legal) {
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (view.role() != Role.DECLARER || view.contract().trump() != Trump.NO_TRUMP
        || view.context().history().isEmpty() || view.trick().isEmpty()
        || facts.allyWinning() || facts.conditions().jokerCalled()
        || !view.hand().contains(mighty) || !view.hand().contains(Joker.INSTANCE)
        || !(view.friendSelection() instanceof CardFriend friend)
        || !(friend.card() instanceof StandardCard named)
        || named.equals(mighty) || view.hand().stream().filter(c -> c instanceof StandardCard s
             && s.suit() == mighty.suit() && !s.equals(mighty)).count() > 1) {
      return Optional.empty();
    }
    var history = view.context().history();
    var previous = history.get(history.size() - 1);
    var leader = view.trick().get(0);
    if (!facts.teams().isAlly(leader.seat()) || !previous.leader().equals(view.self()) || !previous.winner().equals(leader.seat())
        || !(previous.cards().get(0).action() instanceof StandardPlay probe) || probe.call()
        || probe.card().points() != 0 || probe.card().suit() != named.suit()
        || previous.cards().stream().noneMatch(p -> p.seat().equals(leader.seat())
            && p.action().card().equals(named))
        || !(leader.action() instanceof StandardPlay returned) || returned.call()
        || returned.card().suit() == named.suit()) {
      return Optional.empty();
    }
    var mainSuit = view.contract().points() == Bid.MAX_POINTS
        ? PublicContractHistory.fullNoTrumpReturns(view.context().contractHistory()).stream()
            .filter(suit -> suit == returned.card().suit() && suit != mighty.suit()).findFirst()
            .orElse(named.suit())
        : named.suit();
    var main = view.hand().stream().filter(StandardCard.class::isInstance)
        .map(StandardCard.class::cast).filter(c -> c.suit() == mainSuit)
        .sorted(Comparator.comparingInt((StandardCard c) -> c.rank().value()).reversed())
        .toList();
    if (main.size() < 4 || facts.cards().outsideCards(mainSuit).stream().noneMatch(out ->
        out.rank().value() > main.get(1).rank().value()
        && facts.locations().possibleHolders(out).stream().anyMatch(s -> !facts.teams().isAlly(s)))) {
      return Optional.empty();
    }
    var secured = legal.stream().filter(facts.winningActions()::contains)
        .filter(a -> facts.isSecured(new PublicPlay(view.self(), a))).toList();
    if (secured.stream().noneMatch(a -> a.card() == Joker.INSTANCE)
        || secured.stream().anyMatch(a -> a.card() instanceof StandardCard c && !c.equals(mighty))) {
      return Optional.empty();
    }
    return secured.stream().filter(a -> a.card().equals(mighty)).findFirst()
        .map(a -> new PlayDecision(a, "프렌드의 다른 문양 반환은 마이티로 받고, 주력 상위를 뺄 조커를 남깁니다.", true));
  }
}
