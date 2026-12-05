package mighty.ai.play;

import java.util.List;
import java.util.Optional;
import mighty.game.Seat;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.Bid;
import mighty.game.bidding.PublicContractHistory;
import mighty.game.friend.CardFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicTrick;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.Suit;
import mighty.model.Trump;

/** 사이드 탑을 먼저 쓴 주공의 공개 지원 요청을 양쪽에서 같은 기준으로 읽습니다. */
public final class NoTrumpExtraSupport {

  private NoTrumpExtraSupport() {}

  public static Optional<Card> specialFriend(View view) {
    if (view.contract().trump() == Trump.NO_TRUMP
        && view.contract().points() >= 17
        && view.friendSelection() instanceof CardFriend friend
        && (friend.card() instanceof Joker || friend.card().equals(Rules.mighty(Trump.NO_TRUMP)))) {
      return Optional.of(friend.card());
    }
    return Optional.empty();
  }

  public static boolean preparedSide(View view, Suit primary) {
    return view.context().history().stream().anyMatch(trick ->
        trick.leader().equals(view.context().declarer())
            && trick.winner().equals(view.context().declarer())
            && trick.cards().get(0).action() instanceof StandardPlay lead
            && !lead.call()
            && lead.card().points() > 0
            && !lead.card().equals(Rules.mighty(Trump.NO_TRUMP))
            && lead.card().suit() != primary);
  }

  public static Optional<PublicTrick> takenCall(View view, Seat friend) {
    var announced = PlaySupport.announcedReturnSuit(view);
    if (specialFriend(view).isEmpty() || announced.isEmpty() || !preparedSide(view, announced.get())) {
      return Optional.empty();
    }
    var history = view.context().history();
    int index = history.size() - 1;
    while (index >= 0
        && history.get(index).leader().equals(friend)
        && history.get(index).winner().equals(friend)) {
      index--;
    }
    if (index < 0) {
      return Optional.empty();
    }
    var call = history.get(index);
    if (!call.leader().equals(view.context().declarer())
        || !call.winner().equals(friend)
        || !(call.cards().get(0).action() instanceof StandardPlay lead)
        || lead.call()
        || lead.card().points() != 0
        || call.cards().stream().noneMatch(play ->
            play.seat().equals(friend)
                && (play.action().card() instanceof Joker
                    || play.action().card().equals(Rules.mighty(Trump.NO_TRUMP))))) {
      return Optional.empty();
    }
    return Optional.of(call);
  }

  public static List<Suit> returnSuits(View view, PublicTrick call) {
    var conversion = FriendSupportIntent.jokerNoTrumpPriorSuit(view);
    if (conversion.isPresent()) {
      var primary = conversion.get();
      var led = ((StandardPlay) call.cards().get(0).action()).card().suit();
      return List.of(primary == Rules.mighty(Trump.NO_TRUMP).suit() ? led : primary);
    }
    if (view.contract().points() == Bid.MAX_POINTS) {
      var full = PublicContractHistory.fullNoTrumpReturns(view.context().contractHistory());
      if (!full.isEmpty()) {
        return full;
      }
    }
    return PlaySupport.announcedReturnSuit(view).stream().toList();
  }
}
