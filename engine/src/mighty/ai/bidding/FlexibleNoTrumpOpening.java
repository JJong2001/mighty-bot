package mighty.ai.bidding;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import mighty.ai.planning.NoTrumpPlan;
import mighty.ai.planning.NoTrumpPlanner;
import mighty.ai.planning.SpreadNoTrumpPlan;
import mighty.game.bidding.BidOffer;
import mighty.game.observation.BiddingView;
import mighty.game.rule.Rules;
import mighty.model.*;

/** 바닥 전 분산된 승리 자원과 회수·보강 선택지로 노기루 경쟁 한도를 평가합니다. */
final class FlexibleNoTrumpOpening {

  private FlexibleNoTrumpOpening() {}

  /** 바닥 한 장으로 일반 카드 네 장짜리 주력을 만들 수 있는 닷노 비교 후보입니다. */
  static boolean canDevelopFromKitty(BiddingHand hand) {
    if (!hand.hasMighty(Trump.NO_TRUMP) || !hand.hasJoker() || ordinaryWins(hand) < 3) {
      return false;
    }
    var topSuits = Arrays.stream(Suit.values())
        .filter(suit -> hand.ordinaryTopRunLength(suit, Trump.NO_TRUMP) > 0).toList();
    return topSuits.size() >= 2 && topSuits.stream()
        .anyMatch(suit -> hand.ordinaryHolding(suit, Trump.NO_TRUMP).size() == 3);
  }

  // This recognizes only a route worth testing with sampled kitties, not a
  // promise that the original lead, friend, or NT contract survives the kitty.
  static boolean recoverableFirstTrickOrToss(BiddingView view) {
    var hand = BiddingHand.from(view.hand());
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (!hand.contains(mighty)) return false;
    var gun = Rules.gun(Trump.NO_TRUMP);
    for (var main : Suit.values()) {
      int length = hand.ordinaryHolding(main, Trump.NO_TRUMP).size();
      int tops = hand.ordinaryTopRunLength(main, Trump.NO_TRUMP);
      if (length < 4 || tops < 3) continue;
      if (!hand.hasJoker()) {
        if (length - tops > 1) continue;
        if (view.hand().stream().anyMatch(c -> c instanceof StandardCard low
            && low.suit() != main && low.suit() != mighty.suit() && !low.equals(gun)
            && low.points() == 0 && hand.ordinaryHolding(low.suit(), Trump.NO_TRUMP).size() == 1))
          return true;
        continue;
      }
      if (tops != length || Arrays.stream(Suit.values()).anyMatch(s -> s != main
          && hand.ordinaryTopRunLength(s, Trump.NO_TRUMP) > 0)) continue;
      for (var entry : view.bidding().history()) {
        if (entry.seat().equals(view.self()) || !(entry.action() instanceof BidOffer bid)
            || bid.bid().points() < 15) continue;
        for (var side : Suit.values()) {
          if (side == main || side == mighty.suit() || !bid.bid().trump().matches(side)) continue;
          var ace = new StandardCard(side, Rank.ACE);
          if (!hand.contains(ace) && view.hand().stream().anyMatch(c -> c instanceof StandardCard low
              && low.suit() == side && !low.equals(gun) && low.points() == 0)) return true;
        }
      }
    }
    return false;
  }

  static boolean available(BiddingHand hand) {
    if ((hand.hasMighty(Trump.NO_TRUMP) || hand.hasJoker()) && ordinaryWins(hand) >= 5) {
      return true;
    }
    // 마이티를 요청할 수 있고 서로 다른 두 문양에서 연속 승구를 확보한다.
    if (hand.hasJoker() && !hand.hasMighty(Trump.NO_TRUMP)
        && Arrays.stream(Suit.values())
            .filter(s -> hand.ordinaryTopRunLength(s, Trump.NO_TRUMP) >= 2)
            .count() >= 2) return true;
    // 일반 탑의 분산 회수와 콜 제어가 함께 있으면 조커 미보유도 기본 진입만 검토합니다.
    if (hand.hasMighty(Trump.NO_TRUMP)
        && hand.hasGun(Trump.NO_TRUMP)
        && ordinaryWins(hand) >= 4
        && Arrays.stream(Suit.values())
                .filter(suit -> hand.ordinaryTopRunLength(suit, Trump.NO_TRUMP) > 0)
                .count()
            >= 2) return true;
    if (!hand.hasMighty(Trump.NO_TRUMP) || !hand.hasJoker()) {
      return false;
    }
    long aces =
        Arrays.stream(Suit.values())
            .filter(s -> hand.ordinaryHolding(s, Trump.NO_TRUMP).contains(Rank.ACE))
            .count();
    long seconds =
        Arrays.stream(Suit.values())
            .flatMap(s -> hand.ordinaryHolding(s, Trump.NO_TRUMP).ranks().stream())
            .filter(rank -> rank == Rank.KING || rank == Rank.QUEEN)
            .count();
    return aces >= 1 && seconds >= 2;
  }

  static BidAssessment assess(BiddingHand hand, boolean beforeKitty) {
    int ordinary = ordinaryWins(hand);
    // 조커를 직접 보유하면 일반 승리와 마이티 지원을 별개 구에 배치할 수 있습니다.
    int controls = ordinary + (hand.hasJoker() ? 1 : 0) + 1;
    int opening = 15;
    int ceiling = hand.hasJoker() && controls >= 7 ? 16 : 15;
    if (beforeKitty && hasPartialTopControl(hand, ordinary)) {
      ceiling = 16;
      if (Arrays.stream(Suit.values())
          .filter(s -> hand.ordinaryTopRunLength(s, Trump.NO_TRUMP) == 0)
          .map(s -> hand.ordinaryHolding(s, Trump.NO_TRUMP))
          .anyMatch(
              h -> h.ranks().stream().filter(r -> r.value() >= Rank.TEN.value()).count() >= 2)) {
        opening = 16;
      }
      return new BidAssessment(
          Trump.NO_TRUMP,
          true,
          opening,
          ceiling,
          175,
          List.of(
              "두 문양 이상의 일반 탑과 마이티·조커로 선을 잡고 빈 문양을 물패 처리에 씁니다.",
              "탑이 없는 문양의 상위 연결은 바닥과 프렌드 지원을 보고 다시 평가합니다."));
    }
    return new BidAssessment(
        Trump.NO_TRUMP,
        true,
        15,
        ceiling,
        ceiling * 10 + 15,
        List.of(
            "일반 연속 승리 " + ordinary + "구와 특수카드·프렌드 지원을 경쟁 자원으로 평가합니다.",
            "바닥의 미확인 카드는 승리 수에 더하지 않고 실제 버리기 이후 공약을 다시 평가합니다."));
  }

  static boolean supportedBySpreadTops(BiddingHand hand, int points) {
    if (points <= 17 && SpreadNoTrumpPlan.available(hand)) {
      return true;
    }
    return available(hand)
        && Arrays.stream(Suit.values())
                .filter(suit -> hand.ordinaryTopRunLength(suit, Trump.NO_TRUMP) > 0)
                .count()
            >= 2
        && assess(hand, true).ceilingPoints() >= points;
  }

  private static boolean hasPartialTopControl(BiddingHand hand, int ordinary) {
    if (ordinary < 3 || !hand.hasMighty(Trump.NO_TRUMP) || !hand.hasJoker()) {
      return false;
    }
    var occupied =
        Arrays.stream(Suit.values())
            .filter(s -> hand.ordinaryHolding(s, Trump.NO_TRUMP).size() > 0)
            .toList();
    // 열 장에서 한 문양이 비고, 두 문양에 탑이 있으며, 막힌 문양도 상위 보강 여지가 있어야 합니다.
    return occupied.size() == 3
        && occupied.stream().mapToInt(s -> hand.ordinaryHolding(s, Trump.NO_TRUMP).size()).sum()
            == 8
        && occupied.stream().filter(s -> hand.ordinaryTopRunLength(s, Trump.NO_TRUMP) > 0).count()
            == 2
        && occupied.stream()
            .filter(s -> hand.ordinaryTopRunLength(s, Trump.NO_TRUMP) == 0)
            .anyMatch(
                s ->
                    hand.ordinaryHolding(s, Trump.NO_TRUMP).ranks().get(0).value()
                        >= Rank.QUEEN.value());
  }

  static int ordinaryWins(BiddingHand hand) {
    return Arrays.stream(Suit.values())
        .mapToInt(suit -> hand.ordinaryTopRunLength(suit, Trump.NO_TRUMP))
        .sum();
  }

  static Optional<String> fifteenPointRoute(BiddingHand hand, NoTrumpPlan plan) {
    Suit main = plan.primary();
    if (!plan.available()
        || hand.ordinaryHolding(main, Trump.NO_TRUMP).size() < 4
        || hand.ordinaryTopRunLength(main, Trump.NO_TRUMP) < 2) {
      return Optional.empty();
    }
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (plan.friend().equals(mighty) && !hand.contains(mighty) && hand.hasJoker()) {
      // 주력의 한 장벽을 뽑으면 내 점수 카드가 탑이 되고, 다른 문양으로도 선을 잡을 수 있습니다.
      boolean sideEntry =
          Arrays.stream(Suit.values())
              .anyMatch(
                  suit -> suit != main && hand.ordinaryTopRunLength(suit, Trump.NO_TRUMP) > 0);
      if (sideEntry && NoTrumpPlanner.jokerSweepSuit(hand).isPresent()) {
        return Optional.of("주력의 한 장벽을 조커로 뽑고 별도 문양의 탑과 마이티 프렌드로 회수합니다.");
      }
    }
    // 조커프를 찾은 뒤 반환받을 긴 문양에 일반 탑이 있어 마이티를 아낄 수 있습니다.
    Suit returned = mighty.suit();
    if (plan.friend() instanceof Joker
        && hand.contains(mighty)
        && main != returned
        && hand.holding(returned).size() >= 4
        && hand.ordinaryTopRunLength(returned, Trump.NO_TRUMP) > 0) {
      return Optional.of("주력의 연속 탑을 돌리고 조커 프렌드의 반환을 일반 탑으로 받아 마이티를 남깁니다.");
    }
    return Optional.empty();
  }
}
