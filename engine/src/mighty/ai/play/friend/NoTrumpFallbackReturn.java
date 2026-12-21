package mighty.ai.play.friend;

import java.util.*;
import mighty.ai.play.*;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.*;

/** Finds a secondary ordinary entry when the intended No Trump Mighty return is unavailable. */
final class NoTrumpFallbackReturn {
  private NoTrumpFallbackReturn() {}

  static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> ordinary,
      Optional<Action> previous) {
    var nt = Trump.NO_TRUMP;
    var mighty = Rules.mighty(nt);
    if (view.contract().trump() != nt || view.contract().points() >= Bid.MAX_POINTS
        || !view.friendSelection().equals(new CardFriend(mighty))
        || view.hand().contains(Joker.INSTANCE)) return Optional.empty();

    var history = view.context().history();
    var declarer = view.context().declarer();
    int callIndex = history.size() - 1;
    while (callIndex >= 0 && history.get(callIndex).leader().equals(view.self())
        && history.get(callIndex).winner().equals(view.self())) callIndex--;
    if (callIndex <= 0) return Optional.empty();
    var call = history.get(callIndex);
    if (!call.leader().equals(declarer) || !call.winner().equals(view.self())
        || !(call.cards().get(0).action() instanceof StandardPlay lead)
        || lead.call() || lead.card().points() != 0
        || call.cards().stream().noneMatch(p ->
            p.seat().equals(view.self()) && p.action().card().equals(mighty))) return Optional.empty();

    var callSuit = lead.card().suit();
    var announced = PlaySupport.announcedReturnSuit(view);
    var lowRequest = FriendSupportIntent.sideRequest(view);
    if (ordinary.stream().map(a -> ((StandardCard)a.card()).suit()).anyMatch(suit ->
        suit == callSuit || announced.filter(suit::equals).isPresent()
            || lowRequest.filter(suit::equals).isPresent())) return Optional.empty();

    // A declared return or a genuine winner is not merely an inferred exhausted suit.
    var cashed = EnumSet.noneOf(Suit.class);
    for (var suit : Suit.values())
      if (NoTrumpExtraSupport.cashedBefore(view, callIndex, suit)) cashed.add(suit);
    if (cashed.isEmpty() || previous.filter(a -> facts.isSuitTop(a.card())
        || !(a.card() instanceof StandardCard c) || !cashed.contains(c.suit())).isPresent())
      return Optional.empty();

    var opened = EnumSet.noneOf(Suit.class);
    for (var trick : history) opened.add(Rules.conditionsFor(nt, trick.number(),
        trick.cards().get(0).action()).leadSuit());
    var candidates = new EnumMap<Suit, Action>(Suit.class);
    for (var a : ordinary) {
      var c = (StandardCard)a.card();
      if (opened.contains(c.suit()) || c.points() != 0 || c.equals(Rules.gun(nt))
          || facts.cards().isVoid(declarer, c.suit())
          || !FriendReturnSafety.allows(c.suit(), view, facts)) continue;
      var top = new StandardCard(c.suit(), Rank.ACE);
      if (!facts.cards().outsideCards(c.suit()).contains(top)
          || !facts.locations().supportedHolder(declarer, top)) continue;
      candidates.merge(c.suit(), a, (left, right) -> PlaySupport.cheapest(List.of(left, right), view));
    }
    if (candidates.isEmpty()) return Optional.empty();
    // If two unopened suits are indistinguishable, do not let suit order dictate a switch.
    var hinted = candidates.entrySet().stream().filter(e -> facts.locations()
        .suggestedHolders(new StandardCard(e.getKey(), Rank.ACE)).contains(declarer)).toList();
    var options = hinted.isEmpty() ? List.copyOf(candidates.entrySet()) : hinted;
    if (options.size() != 1) return Optional.empty();
    return Optional.of(new PlayDecision(options.get(0).getValue(),
        "약속된 반환이 없고 진행한 문양의 윗장이 막혀, 주공이 일반 탑으로 받을 수 있는 새 문양을 낮게 돌립니다.",
        true));
  }
}
