package mighty.ai.preparation;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import mighty.ai.analysis.HoldingControl;
import mighty.ai.bidding.BiddingHand;
import mighty.ai.planning.NoTrumpPlan;
import mighty.ai.planning.NoTrumpPlanner;
import mighty.ai.planning.SuitFriendPlan;
import mighty.game.friend.CardFriend;
import mighty.game.friend.FriendSelection;
import mighty.game.observation.FriendView;
import mighty.game.rule.Rules;
import mighty.model.*;

/** 남길 패의 기루 장수, 사이드 회수와 상위 연결을 평가합니다. 묻는 점수는 부차적입니다. */
public final class RetainedHandEvaluator {

  /** 동점에서는 프렌드가 버림패를 몰라도 알아볼 수 있는 일반 탑을 남깁니다. */
  public int visibleTopCount(List<Card> kept, Trump trump) {
    int count = 0;
    for (Suit suit : Suit.values()) {
      var top =
          java.util.Arrays.stream(Rank.values())
              .map(rank -> new StandardCard(suit, rank))
              .filter(card -> !card.equals(mighty.game.rule.Rules.mighty(trump)))
              .max(java.util.Comparator.comparingInt(card -> card.rank().value()))
              .orElseThrow();
      if (kept.contains(top)) {
        count++;
      }
    }
    return count;
  }

  record Assessment(
      int entries, int voids, int exposedPoints, int buriedPoints, boolean keepsGun,
      int protectedPoints, int primaryLength, int longSide, boolean controlsGun,
      int topCards,
      int development,
      int trumps,
      boolean mighty,
      boolean joker,
      boolean hasNoTrumpPlan) {

    boolean sameControls(Assessment other) {
      return trumps == other.trumps
          && mighty == other.mighty
          && joker == other.joker
          && hasNoTrumpPlan == other.hasNoTrumpPlan && controlsGun == other.controlsGun;
    }
  }

  Assessment assess(List<Card> kept, List<Card> discarded, Trump trump) {
    BiddingHand hand = BiddingHand.from(kept);
    Optional<NoTrumpPlan> noTrump =
        trump == Trump.NO_TRUMP
            ? Optional.of(NoTrumpPlanner.analyze(hand, discarded))
            : Optional.empty();
    Map<Suit, HoldingControl> controls = new EnumMap<>(Suit.class);
    for (Suit suit : Suit.values()) {
      controls.put(suit, HoldingControl.analyze(kept, discarded, trump, suit));
    }
    var sideFriend = SuitFriendPlan.choose(hand, discarded, trump);
    int trumps = hand.trumpCount(trump);
    boolean mighty = hand.hasMighty(trump);
    boolean joker = hand.hasJoker();
    boolean hasNoTrumpPlan = noTrump.filter(NoTrumpPlan::available).isPresent();
    int topCards = 0;
    int development = 0;
    int entries = 0, voids = 0, exposed = 0, protectedPoints = 0, longSide = 0;
    int primaryLength = 0;
    if (hasNoTrumpPlan) {
      var primary = controls.get(noTrump.orElseThrow().primary());
      int mainRun = primary.topRun();
      if (mainRun > 0 && noTrump.orElseThrow().jokerBreaks() <= 1) primaryLength = primary.length();
    }
    for (Suit suit : Suit.values()) {
      var holding = hand.ordinaryHolding(suit, trump);
      var control = controls.get(suit);
      int run = control.topRun();
      topCards += run;
      if (trump.matches(suit)) continue;
      if (run > 0) {
        entries++;
        if (hasNoTrumpPlan && run < holding.size()) primaryLength = Math.max(primaryLength, holding.size());
        protectedPoints += supportedPoints(holding.ranks(), discarded, trump, suit, run);
      } else if (holding.size() > 0) {
        int points = (int) holding.ranks().stream().filter(r -> r.value() >= Rank.TEN.value()).count();
        int cover = holding.size() - points;
        if (trump != Trump.NO_TRUMP && cover >= control.blockers()) {
          // 상대 상위를 모두 따라낸 뒤 남는 단독 점수는 승격할 수 있다.
          protectedPoints += Math.min(points, control.connected());
        }
        exposed += Math.min(points, Math.max(0, control.blockers() - cover));
        if (trump != Trump.NO_TRUMP && control.possibleWinners() > 1) {
          // 한 번 승격한 뒤에도 돌릴 카드가 남는 부기루만 간 기회보다 우선한다.
          longSide = Math.max(longSide, control.possibleWinners());
        }
      } else if (trump != Trump.NO_TRUMP) {
        voids++;
      }
      if (run == 0 && control.blockers() > 0 && control.connected() >= 2) {
        boolean sideEntry =
            mighty
                || Arrays.stream(Suit.values())
                    .anyMatch(other -> other != suit && controls.get(other).topRun() > 0);
        boolean friendRemovesBlocker =
            noTrump
                    .filter(NoTrumpPlan::available)
                    .map(NoTrumpPlan::friend)
                    .filter(
                        card ->
                            card instanceof StandardCard target
                                && target.suit() == suit
                                && !target.equals(Rules.mighty(trump))
                                && target.rank().value() > holding.ranks().get(0).value())
                    .isPresent()
                || sideFriend
                    .filter(
                        plan ->
                            plan.openingSuit() == suit && plan.selection() instanceof CardFriend)
                    .isPresent();
        // 장벽을 뺄 수단, 남은 연결, 별도의 회수 수단이 모두 있는 경우에만 조건부 가치를 줍니다.
        int removalOptions = (joker ? 1 : 0) + (friendRemovesBlocker ? 1 : 0);
        if (sideEntry && control.blockers() <= removalOptions) {
          development += control.connected();
        }
      }
    }
    // 총은 노기루 조커 처리 경로이며, 단순 비점수 물패로 버리지 않습니다.
    var gun = Rules.gun(trump);
    var ace = new StandardCard(gun.suit(), Rank.ACE);
    boolean losesPromotedKing = discarded.contains(new StandardCard(gun.suit(), Rank.KING))
        && !hand.contains(ace) && !discarded.contains(ace);
    boolean controlsGun = trump != Trump.NO_TRUMP || joker
        || hand.contains(gun) && !losesPromotedKing;
    return new Assessment(
        entries, voids, exposed, discarded.stream().mapToInt(Card::points).sum(),
        hand.contains(gun), protectedPoints, primaryLength, longSide, controlsGun,
        topCards,
        development,
        trumps,
        mighty,
        joker,
        hasNoTrumpPlan);
  }

  // 회수 수단이 전혀 없는 후보에서만 조커콜 보존 여부를 비교합니다.
  static boolean losesJokerControl(FriendView view, FriendSelection friend) {
    return view.discardedCards().contains(Rules.gun(view.contract().trump()))
        && !view.hand().contains(Joker.INSTANCE)
        && !(friend instanceof CardFriend called && called.card().equals(Joker.INSTANCE));
  }

  /** 탑카 뒤의 점수는 실제 연결이나 받침이 있을 때만 지원 가치를 더합니다. */
  private static long supportedPoints(
      List<Rank> held, List<Card> removed, Trump trump, Suit suit, int topRun) {
    var tail = new java.util.HashSet<>(held.subList(topRun, held.size()));
    var available =
        java.util.Arrays.stream(Rank.values())
            .filter(
                rank -> !new StandardCard(suit, rank).equals(mighty.game.rule.Rules.mighty(trump)))
            .filter(rank -> !removed.contains(new StandardCard(suit, rank)))
            .sorted(java.util.Comparator.comparingInt(Rank::value))
            .toList();
    long topPoints =
        held.stream().limit(topRun).filter(rank -> rank.value() >= Rank.TEN.value()).count();
    long connectedPoints =
        tail.stream()
            .filter(rank -> rank.value() >= Rank.TEN.value())
            .filter(
                rank -> {
                  int index = available.indexOf(rank);
                  return index > 0 && tail.contains(available.get(index - 1))
                      || index + 1 < available.size() && tail.contains(available.get(index + 1));
                })
            .count();
    return topPoints + connectedPoints;
  }
}
