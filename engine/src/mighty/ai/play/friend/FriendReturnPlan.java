package mighty.ai.play.friend;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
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
import mighty.game.bidding.Bid;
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

    Optional<PlayDecision> fallback = Optional.empty();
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
      // 풀노에서 주공의 결장이 확인된 문양은 다른 반환 경로가 없을 때만 쓴다.
      // 별도 20 문양 요청과 프렌드의 독립 승구는 앞 단계에서 이미 검토했다.
      if (view.contract().trump() == Trump.NO_TRUMP && view.contract().points() == Bid.MAX_POINTS
          && facts.cards().isVoid(view.context().declarer(), suit)
          && returning.stream().noneMatch(facts::isMasterLead)) {
        if (fallback.isEmpty()) {
          var other = ordinary.stream().filter(a -> {
            Suit candidate = ((StandardCard) a.card()).suit();
            return !facts.cards().isVoid(view.context().declarer(), candidate)
                && facts.locations().countRange(view.context().declarer(), candidate).maximum() > 0
                && FriendReturnSafety.allows(candidate, view, facts)
                && !FriendReturnSafety.risksMightyAttack(candidate, view, facts);
          }).toList();
          if (!other.isEmpty())
            fallback = Optional.of(new PlayDecision(PlaySupport.cheapest(other, view),
                "풀노에서 주공의 결장 문양을 피하고 일반패 회수가 가능한 문양으로 반환합니다."));
        }
        if (fallback.isPresent()) continue;
      }
      return Optional.of(
          new PlayDecision(
              PlaySupport.highest(returning), "공개된 운영·요청 문양을 높은 카드부터 반환해 주공에게 서열을 알립니다."));
    }
    return fallback;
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
}
