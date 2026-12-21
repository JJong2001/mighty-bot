package mighty.ai.play.friend;

import java.util.List;
import java.util.Optional;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.PlaySupport;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.PublicContractHistory;
import mighty.game.friend.CardFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.Rank;
import mighty.model.StandardCard;
import mighty.model.Trump;

/** An optional public continuation after a low-card Mighty handoff. */
final class NoTrumpMidTossFriend {
  static final String EXPERIMENT = "mighty.experimental.noTrumpMidTossFriend";

  private NoTrumpMidTossFriend() {}

  static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> ordinary) {
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (!Boolean.parseBoolean(System.getProperty(EXPERIMENT, "true")) || view.contract().trump() != Trump.NO_TRUMP
        || !view.friendSelection().equals(new CardFriend(mighty))) {
      return Optional.empty();
    }
    var history = view.context().history();
    var declarer = view.context().declarer();
    int callIndex = history.size() - 1;
    while (callIndex >= 0 && history.get(callIndex).leader().equals(view.self())
        && history.get(callIndex).winner().equals(view.self())) {
      callIndex--;
    }
    if (callIndex < 1) return Optional.empty();
    var call = history.get(callIndex);
    if (!call.leader().equals(declarer) || !call.winner().equals(view.self())
        || !(call.cards().get(0).action() instanceof StandardPlay lead) || lead.call()
        || lead.card().points() != 0 || call.cards().stream().noneMatch(p ->
            p.seat().equals(view.self()) && p.action().card().equals(mighty))) {
      return Optional.empty();
    }
    var start = history.get(callIndex - 1);
    if (!start.leader().equals(declarer) || !start.winner().equals(declarer)
        || !(start.cards().get(0).action() instanceof StandardPlay cashed) || cashed.call()
        || cashed.card().equals(mighty) || cashed.card().suit() == lead.card().suit()
        || cashed.card().points() == 0) return Optional.empty();

    var givenSuit = cashed.card().suit();
    var returnSuit = lead.card().suit();
    boolean ownSignal = view.context().auction().stream()
        .anyMatch(entry -> entry.seat().equals(view.self()) && entry.action() instanceof BidOffer offer
            && offer.bid().points() >= 16 && offer.bid().trump().matches(givenSuit));
    if (!ownSignal || PlaySupport.announcedReturnSuit(view).filter(s -> s != returnSuit).isPresent()
        || PublicContractHistory.fullNoTrumpReturns(view.context().contractHistory()).stream()
            .findFirst().filter(s -> s != returnSuit).isPresent()) {
      return Optional.empty();
    }

    // A low call is evidence for a return, not proof that declarer owns the ace.
    var returnAce = new StandardCard(returnSuit, Rank.ACE);
    if (returnAce.equals(mighty) || !facts.locations().possibleHolders(returnAce).contains(declarer)
        || !FriendReturnSafety.allows(returnSuit, view, facts)) return Optional.empty();
    var returning = ordinary.stream()
        .filter(a -> ((StandardCard) a.card()).suit() == returnSuit).toList();
    if (returning.isEmpty()) return Optional.empty();
    boolean full = view.contract().points() == Bid.MAX_POINTS;
    var promoted = ordinary.stream()
        .filter(a -> {
          var card = (StandardCard) a.card();
          return card.suit() == givenSuit && card.rank().value() < cashed.card().rank().value();
        })
        .filter(a -> !full || facts.isMasterLead(a))
        .toList();
    var cash = FriendSideCash.choose(view, facts, promoted);
    if (cash.isPresent()) {
      return cash.map(d -> new PlayDecision(d.action(),
          "주공이 내 입찰 문양의 윗장을 걷어 준 뒤 낮게 마이티로 연결했습니다. 반환 문양을 남기고 승구를 씁니다.", true));
    }

    boolean supported = history.subList(callIndex + 1, history.size()).stream()
        .anyMatch(t -> t.cards().get(0).action() instanceof StandardPlay own
            && own.card().suit() == givenSuit);
    if (!supported || full) return Optional.empty();
    // Keep the normal side win policy when another cash is already available.
    var side = ordinary.stream().filter(a -> ((StandardCard) a.card()).suit() != returnSuit).toList();
    if (FriendSideCash.choose(view, facts, side).isPresent()) return Optional.empty();
    return Optional.of(new PlayDecision(PlaySupport.cheapest(returning, view),
        "프렌드의 추가 승구를 처리했으므로 마이티를 부른 문양으로 선을 돌립니다.", true));
  }
}
