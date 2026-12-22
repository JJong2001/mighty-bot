package mighty.ai.play.friend;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import mighty.ai.PersonalStrategyDefaults;
import java.util.Map;
import java.util.Optional;
import mighty.ai.play.FriendSupportIntent;
import mighty.ai.play.JokerSuitPlan;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.PlaySupport;
import mighty.game.Seat;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.rule.Rules;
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
      var low = lowSideReturn(view, facts, suit, returning);
      if (low.isPresent()) return low;
      var ordinaryReturn = PlaySupport.highest(returning);
      return NoTrumpFallbackReturn.choose(view, facts, ordinary, Optional.of(ordinaryReturn))
          .or(() -> Optional.of(new PlayDecision(ordinaryReturn,
              "공개된 운영·요청 문양을 높은 카드부터 반환해 주공에게 서열을 알립니다.")));
    }
    return NoTrumpFallbackReturn.choose(view, facts, ordinary, Optional.empty());
  }

  static Optional<PlayDecision> developedSide(View view, PlayFacts facts, List<Action> ordinary) {
    var trump = view.contract().trump();
    if (trump == Trump.NO_TRUMP || JokerSuitPlan.enemiesMayHoldTrump(view, facts))
      return Optional.empty();
    var declarer = view.context().declarer();
    var suits = new LinkedHashSet<Suit>();
    // 프렌드가 탑을 먼저 챙겨도 주공의 마지막 부기루 요청은 남아 있다.
    var history = view.context().history();
    for (int i = history.size() - 1; i >= 0; i--) {
      var trick = history.get(i);
      if (trick.leader().equals(declarer)
          && trick.cards().get(0).action() instanceof StandardPlay lead
          && !lead.call() && !trump.matches(lead.card().suit())
          && !lead.card().equals(Rules.mighty(trump))
          && (lead.card().points() == 0 || trick.winner().equals(view.self())))
        suits.add(lead.card().suit());
    }
    for (Suit suit : Suit.values()) {
      var signal = facts.declarerSuits().assess(suit);
      if (signal.sideCandidate() && signal.reinforced()) suits.add(suit);
    }
    for (var suit : suits) {
      if (facts.cards().isVoid(declarer, suit)
          || facts.locations().countRange(declarer, suit).maximum() == 0
          || FriendReturnSafety.risksMightyAttack(suit, view, facts)
          || !FriendReturnSafety.allows(suit, view, facts)) continue;
      var returning = ordinary.stream()
          .filter(a -> ((StandardCard) a.card()).suit() == suit).toList();
      if (!returning.isEmpty())
        return Optional.of(new PlayDecision(PlaySupport.highest(returning),
            "야당 기루가 정리되어 주공이 요청하거나 개발한 부기루의 상위를 빼도록 반환합니다."));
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

  static final String LOW_SIDE = PersonalStrategyDefaults.LOW_SIDE_RETURN;

  // Cashing a side ace once does not by itself ask for a high-card signal.
  static Optional<PlayDecision> lowSideReturn(View view, PlayFacts facts, Suit suit,
      List<Action> returning) {
    if (!PersonalStrategyDefaults.enabled(LOW_SIDE) || view.contract().trump() != Trump.NO_TRUMP
        || view.contract().points() == 20 || !view.trick().isEmpty()
        || !view.publicCardHistory().hasBeenPlayed(Rules.mighty(Trump.NO_TRUMP))
        || FriendSupportIntent.returnSuit(view).filter(suit::equals).isPresent()
        || PublicContractHistory.suitsMostRecentFirst(view.context().contractHistory()).contains(suit))
      return Optional.empty();
    var high = PlaySupport.highest(returning).card();
    if (high.points() == 0 || facts.isSuitTop(high)) return Optional.empty();
    var leads = view.context().history().stream()
        .filter(t -> t.leader().equals(view.context().declarer()))
        .filter(t -> t.cards().get(0).action() instanceof StandardPlay p && p.card().suit() == suit)
        .toList();
    if (leads.size() != 1 || !leads.get(0).winner().equals(view.context().declarer())
        || !(leads.get(0).cards().get(0).action() instanceof StandardPlay ace)
        || ace.card().rank() != mighty.model.Rank.ACE
        || ace.card().equals(Rules.mighty(Trump.NO_TRUMP))) return Optional.empty();
    return returning.stream().filter(a -> a instanceof StandardPlay p && !p.call()
            && p.card().points() == 0 && p.card().suit() == suit)
        .min(java.util.Comparator.comparingInt(a -> ((StandardCard)a.card()).rank().value()))
        .map(a -> new PlayDecision(a, "Return low after the side Ace to avoid exposing a point.", true));
  }
}
