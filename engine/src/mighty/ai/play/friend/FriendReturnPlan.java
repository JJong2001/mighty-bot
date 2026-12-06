package mighty.ai.play.friend;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import mighty.ai.play.FriendSupportIntent;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.PlaySupport;
import mighty.game.Seat;
import mighty.game.action.Action;
import mighty.game.bidding.PublicContractHistory;
import mighty.game.observation.View;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** 반환 문양과 카드 순서를 함께 결정합니다. 구 번호와 지정 카드의 숫자는 사용하지 않습니다. */
final class FriendReturnPlan {

  private static final int OPPONENT_TRUMP_CONTINUE_MIN = 2;
  private static final int DECLARER_TRUMP_MIN = 1;

  private FriendReturnPlan() {}

  static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> ordinary) {
    var suits = new LinkedHashSet<Suit>();
    if (view.contract().trump() == Trump.NO_TRUMP) {
      FriendSupportIntent.returnSuit(view).ifPresent(suits::add);
      suits.addAll(PlaySupport.returnSuits(view));
    } else {
      PublicContractHistory.suitOf(view.contract().trump()).ifPresent(suits::add);
    }

    for (Suit suit : suits) {
      if (!FriendReturnSafety.allows(suit, view, facts)) {
        continue;
      }
      var returning =
          ordinary.stream()
              .filter(action -> ((StandardCard) action.card()).suit() == suit)
              .toList();
      if (returning.isEmpty()
          || (view.contract().trump().matches(suit) && !trumpReturn(view, facts).continues())) {
        continue;
      }
      return Optional.of(
          new PlayDecision(
              PlaySupport.highest(returning), "공개된 운영·요청 문양을 높은 카드부터 반환해 주공에게 서열을 알립니다."));
    }
    return Optional.empty();
  }

  record TrumpReturn(
      int outside,
      Map<Seat, Integer> opponentUpperBounds,
      boolean lastDeclarerTrump,
      boolean continues) {}

  static TrumpReturn trumpReturn(View view, PlayFacts facts) {
    var suit = PublicContractHistory.suitOf(view.contract().trump());
    if (suit.isEmpty()) {
      return new TrumpReturn(0, Map.of(), false, false);
    }
    var trumps = facts.cards().trumps();
    int outside = trumps.outside().size();
    var depleted = trumps.likelyDepletedOpponents(facts);
    var declarer = view.context().declarer();
    var opponents = new LinkedHashMap<Seat, Integer>();
    boolean allOpponentsDepleted = true;
    for (Seat seat : view.context().playOrder().seats()) {
      if (!facts.teams().isAlly(seat)) {
        boolean exhausted = facts.cards().isVoid(seat, suit.get()) || depleted.contains(seat);
        allOpponentsDepleted &= exhausted;
        // 공개 상한이 넓어도 주공의 기루 한 장을 빼고 야당이 가질 수 있는 장수를 봅니다.
        int upper =
            exhausted
                ? 0
                : Math.min(
                    facts.locations().countRange(seat, suit.get()).maximum(),
                    Math.max(0, outside - DECLARER_TRUMP_MIN));
        opponents.put(seat, upper);
      }
    }
    var declarerRange = facts.locations().countRange(declarer, suit.get());
    boolean declarerVoid = facts.cards().isVoid(declarer, suit.get());
    boolean lastDeclarerTrump =
        !declarerVoid
            && outside > 0
            && declarerRange.maximum() >= DECLARER_TRUMP_MIN
            && (outside > DECLARER_TRUMP_MIN && declarerRange.maximum() == DECLARER_TRUMP_MIN
                || outside == DECLARER_TRUMP_MIN && allOpponentsDepleted
                || trumps.remainingHand(declarer) == DECLARER_TRUMP_MIN);
    boolean hasReturn = !trumps.own().isEmpty() || view.hand().contains(Joker.INSTANCE);
    boolean continues =
        outside > 0
            && hasReturn
            && !declarerVoid
            && !lastDeclarerTrump
            && FriendSupportIntent.sideRequest(view).isEmpty()
            && opponents.values().stream().anyMatch(upper -> upper >= OPPONENT_TRUMP_CONTINUE_MIN);
    if (trumps.avoidExchange(facts) || trumps.exchangeOutlook(facts).wastesAlliedControl()) {
      continues = false;
    }
    return new TrumpReturn(outside, Map.copyOf(opponents), lastDeclarerTrump, continues);
  }
}
