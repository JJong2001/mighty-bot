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
    var led = ((StandardPlay) call.cards().get(0).action()).card().suit();
    var conversion = jokerConversionTarget(view,led,view.context().history().indexOf(call),true);
    if (conversion.isPresent()) return List.of(conversion.get());
    if (view.contract().points() == Bid.MAX_POINTS) {
      var full = PublicContractHistory.fullNoTrumpReturns(view.context().contractHistory());
      if (!full.isEmpty()) {
        return full;
      }
    }
    return PlaySupport.announcedReturnSuit(view)
        .map(suit -> cashedAnnouncedRun(view, call, suit) ? led : suit).stream().toList();
  }

  /** 호출 직전 같은 문양의 일반 탑을 연속으로 거뒀다는 공개 증거를 공유합니다. */
  public static boolean cashedAnnouncedRun(View view, PublicTrick call, Suit announced) {
    return cashedBefore(view, view.context().history().indexOf(call), announced);
  }

  /**
   * The old denomination is a useful return hypothesis, not a promise that
   * survives a new direct call. A publicly established master cashed in that
   * old suit immediately before a low call in another suit is evidence that
   * declarer has moved on; a single cash can suffice. Do not infer that all
   * cards of the old suit are gone, or abandon an untouched old denomination.
   * Full-NT explicit return declarations are a separate protocol.
   */
  public static Optional<Suit> jokerConversionTarget(View view,Suit led,int callIndex,boolean lowCall) {
    return FriendSupportIntent.jokerNoTrumpPriorSuit(view).map(prior->{
      if(prior==led) return led;
      if(cashedBefore(view,callIndex,prior)) return led;
      if(lowCall && (prior==Rules.mighty(Trump.NO_TRUMP).suit()
          || consecutivePublicMasterCashes(view,callIndex,prior)>0)) return led;
      return prior;
    });
  }

  public static Suit jokerReturn(View view, Suit led, int callIndex) {
    var conversion=jokerConversionTarget(view,led,callIndex,true);
    if(conversion.isPresent()) return conversion.get();
    var announced = PlaySupport.announcedReturnSuit(view).orElse(led);
    return announced == Rules.mighty(Trump.NO_TRUMP).suit()
        || cashedBefore(view, callIndex, announced) ? led : announced;
  }

  /** 일반 승구와 요청 문양 반환을 모두 관측해야 주공이 조커 위치를 추정한다. */
  public static Optional<Seat> probableJoker(View view) {
    if (view.role() != mighty.game.Role.DECLARER) return Optional.empty();
    var seats = new java.util.HashSet<Seat>();
    var history = view.context().history();
    for (int i = 0; i < history.size(); i++) {
      var call = history.get(i);
      var seat = call.winner();
      if (!ordinaryJokerSupport(view, call, seat)) continue;
      var target = jokerReturn(view, ((StandardPlay) call.cards().get(0).action()).card().suit(), i);
      for (int j = i + 1; j <= history.size(); j++) {
        var plays = j == history.size() ? view.trick() : history.get(j).cards();
        if (plays.isEmpty() || !plays.get(0).seat().equals(seat)) break;
        if (plays.get(0).action() instanceof StandardPlay play && !play.call()
            && play.card().suit() == target) {
          seats.add(seat);
          break;
        }
        if (j == history.size() || !history.get(j).winner().equals(seat)) break;
      }
    }
    return seats.size() == 1 ? seats.stream().findFirst() : Optional.empty();
  }

  public static boolean ordinaryJokerSupport(View view, PublicTrick call, Seat seat) {
    return view.contract().trump() == Trump.NO_TRUMP && view.contract().points() >= 15
        && view.contract().points() < Bid.MAX_POINTS
        && view.friendSelection() instanceof CardFriend friend && friend.card() instanceof Joker
        && view.context().friendStatus() instanceof mighty.game.friend.UnrevealedFriend
        && !call.number().isFirst() && call.leader().equals(view.context().declarer())
        && !seat.equals(call.leader()) && call.winner().equals(seat)
        && call.cards().get(0).action() instanceof StandardPlay lead && !lead.call()
        && lead.card().points() == 0
        && call.cards().stream().anyMatch(p -> p.seat().equals(seat)
            && p.action() instanceof StandardPlay win && win.card().suit() == lead.card().suit()
            && !win.card().equals(Rules.mighty(Trump.NO_TRUMP)));
  }

  /** Two consecutive public master leads before the call can finish a former return target. */
  public static boolean cashedBefore(View view, int callIndex, Suit announced) {
    return consecutivePublicMasterCashes(view,callIndex,announced)>=2;
  }

  private static int consecutivePublicMasterCashes(View view,int callIndex,Suit announced) {
    var history = view.context().history();
    int index = callIndex - 1;
    var declarer = view.context().declarer();
    var mightyCard = Rules.mighty(Trump.NO_TRUMP);
    int cashes = 0;
    for (; index >= 0; index--) {
      var trick = history.get(index);
      if (!trick.leader().equals(declarer) || !trick.winner().equals(declarer)
          || !(trick.cards().get(0).action() instanceof StandardPlay play)
          || play.call() || play.card().suit() != announced || play.card().equals(mightyCard)) break;
      var card = play.card();
      var seen = history.subList(0, index).stream()
          .flatMap(previous -> previous.cards().stream()).map(entry -> entry.action().card())
          .collect(java.util.stream.Collectors.toSet());
      boolean top = java.util.Arrays.stream(mighty.model.Rank.values())
          .filter(rank -> rank.value() > card.rank().value())
          .map(rank -> new mighty.model.StandardCard(announced, rank))
          .allMatch(higher -> higher.equals(mightyCard) || seen.contains(higher));
      if (!top) break;
      cashes++;
    }
    return cashes;
  }
}
