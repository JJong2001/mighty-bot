package mighty.ai.bidding;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.ai.evaluation.PairedSettlementComparison;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.model.Suit;
import mighty.model.Trump;

/** 자기의 첫 선언을 평가합니다. 상대의 입찰을 설명하는 빈도표와는 독립입니다. */
final class FirstBidPolicy {

  private static final int FIFTEEN_DISGUISE_PERCENT = 40;
  private static final int SIXTEEN_DISGUISE_PERCENT = 15;
  private static final int SEVENTEEN_DISGUISE_PERCENT = 0;
  // 명목 정산점 단위입니다. 기본 기루 공약에서 실패 폭 1점의 기본 비용을 넘기지 않습니다.
  static final double MAX_DISGUISE_LOSS = 2.0;
  private static final int MAX_DISGUISE_CANDIDATES = 2;
  private static final int MIN_PAIRED_DEALS = 3;

  private final BiddingHand hand;
  private final List<BidAssessment> suits;
  private final BidAssessment noTrump;

  FirstBidPolicy(BiddingHand hand) {
    this.hand = hand;
    suits = java.util.Arrays.stream(Trump.values())
        .filter(trump -> trump != Trump.NO_TRUMP)
        .map(trump -> SuitBidEvaluator.assess(CandidateResources.from(hand, trump)))
        .toList();
    noTrump = NoTrumpBidEvaluator.assess(CandidateResources.from(hand, Trump.NO_TRUMP), List.of());
  }

  private BidAssessment assessment(Trump trump) {
    return trump == Trump.NO_TRUMP ? noTrump
        : suits.stream().filter(candidate -> candidate.trump() == trump).findFirst().orElseThrow();
  }

  // A bridge to 16 in the same suit buys nothing while 15 is still available.
  // Keep genuine no-trump plans and unresolved kitty exploration in the auction.
  List<BidOffer> openingOffers(List<BidOffer> offers) {
    var nt = new BidOffer(new Bid(15, Trump.NO_TRUMP));
    if (!offers.contains(nt)) return offers;
    var target = EarlyAuctionPlan.beforeKitty(hand, nt.bid(), nt.bid());
    if (target.isEmpty() || target.get().points() != 16
        || target.get().trump() == Trump.NO_TRUMP) return offers;
    var lower = new BidOffer(new Bid(15, target.get().trump()));
    if (!offers.contains(lower)) return offers;
    return offers.stream().filter(o -> !o.equals(nt)).toList();
  }

  /** 바닥을 보지 않아도 마쪼와 일반 탑으로 모두 이기거나 장문양 한 장만 남는 패. */
  boolean canOpenFullNoTrump() {
    var nt = Trump.NO_TRUMP;
    if (!hand.hasMighty(nt) || !hand.hasJoker()) return false;
    int loose = 0;
    for (var suit : Suit.values()) {
      int length = hand.ordinaryHolding(suit, nt).size();
      int tops = hand.ordinaryTopRunLength(suit, nt);
      if (length == tops) continue;
      // 단독 물패는 회수를 보장하지 않는다. 같은 문양에서 이미 과반을 소진할 수 있어야 한다.
      loose += length - tops;
      if (loose > 1 || tops + 2 < mighty.model.Rank.values().length - length) return false;
    }
    return true;
  }

  /** 마이티는 프렌드 호출에, 조커는 주력 승격에 각각 한 번만 쓴다. */
  Optional<BidOffer> fullOpening() {
    var nt = Trump.NO_TRUMP;
    if (canOpenFullNoTrump()) return Optional.of(new BidOffer(new Bid(Bid.MAX_POINTS, nt)));
    if (!hand.hasJoker() || hand.hasMighty(nt)) return Optional.empty();

    var main = mighty.game.rule.Rules.mighty(nt).suit();
    int tops = hand.ordinaryTopRunLength(main, nt);
    int length = hand.holding(main).size();
    // 마이티는 외부에 있다. 나머지 일반 카드가 한 곳에 몰리면 실패할 수 있다.
    if (tops < 3 || length < 6) return Optional.empty();
    int returns = 0;
    int calls = 0;
    for (var suit : Suit.values()) {
      if (suit == main || hand.holding(suit).size() == 0) continue;
      int wins = hand.ordinaryTopRunLength(suit, nt);
      if (wins == 0) return Optional.empty();
      returns++;
      calls += hand.holding(suit).size() - wins;
    }
    if (returns < 2 || calls != 1) return Optional.empty();
    return java.util.Arrays.stream(Trump.values())
        .filter(trump -> trump.matches(main))
        .map(trump -> new BidOffer(new Bid(Bid.MAX_POINTS, trump)))
        .findFirst();
  }

  boolean genuine(Bid bid) {
    var assessment = assessment(bid.trump());
    return assessment.canCompete() && bid.points() <= assessment.ceilingPoints();
  }

  /** 첫 응수에서 상대가 내 유일한 기루 후보를 먼저 불렀을 때만 적용한다. */
  boolean dependsOnContestedSuit(Bid rival) {
    var trump = rival.trump();
    if (trump == Trump.NO_TRUMP || rival.points() < 15 || rival.points() > 16
        || hand.hasJoker() || noTrump.canCompete()) return false;
    var main = CandidateResources.from(hand, trump);
    if (!assessment(trump).canCompete() || main.has(mighty.model.Rank.ACE)
        || suits.stream().anyMatch(other -> other.trump() != trump && other.canCompete()
            && other.ceilingPoints() > rival.points())) return false;
    // 마이티가 있으면 상대의 프렌드로도 받을 수 있다. 별도 A나 긴 기루가 있으면 경쟁한다.
    if (main.mighty()) return main.sideAces() == 0 && main.length() <= 5;
    // 상위가 없는 짧은 기루는 바닥에서 기루와 회수 수단을 모두 얻어야 한다.
    return main.length() <= 4 && !main.has(mighty.model.Rank.KING)
        && !main.has(mighty.model.Rank.QUEEN) && main.sideAces() <= 1;
  }

  Optional<BidOffer> kittyDevelopmentOffer(List<BidOffer> legal, List<BidOffer> existing) {
    if (existing.stream().anyMatch(offer -> offer.bid().trump() == Trump.NO_TRUMP)
        || !FlexibleNoTrumpOpening.canDevelopFromKitty(hand)) return Optional.empty();
    return legal.stream().filter(offer -> offer.bid().points() == 15
        && offer.bid().trump() == Trump.NO_TRUMP).findFirst();
  }

  /** 숫자와 문양은 각각 비교합니다. 같은 문양의 더 높은 숫자는 다음 입찰에 남깁니다. */
  List<BidOffer> genuineOffers(List<BidOffer> legal) {
    var needsBridge = legal.stream().anyMatch(offer -> offer.bid().trump() == Trump.NO_TRUMP
        && (offer.bid().points() == 15 || offer.bid().points() == 16) && !genuine(offer.bid()));
    var early = needsBridge ? EarlyAuctionPlan.assess(hand) : null;
    var ordered = legal.stream()
        .filter(offer -> offer.bid().points() >= 15 && offer.bid().points() <= 17)
        .filter(offer -> genuine(offer.bid())
            || early != null && offer.bid().trump() == Trump.NO_TRUMP
                && early.restoration(offer.bid()).isPresent())
        .sorted(Comparator.comparingInt((BidOffer offer) -> stage(offer.bid()))
            .thenComparing(offer -> assessment(offer.bid().trump()), BidAssessment.ROUTE_ORDER.reversed())
            .thenComparing(offer -> !hand.hasMighty(offer.bid().trump()))
            .thenComparing(Comparator.comparingInt(
                (BidOffer offer) -> hand.trumpCount(offer.bid().trump())).reversed()))
        .toList();
    var seen = java.util.EnumSet.noneOf(Trump.class);
    var accepted = ordered.stream().filter(offer -> seen.add(offer.bid().trump())).toList();
    AuctionDiagnostics.screen(legal, accepted, offer -> {
      var bid = offer.bid();
      if (bid.points() < 15 || bid.points() > 17) return "FIRST_BID_RANGE";
      if (ordered.contains(offer)) return "SAME_TRUMP_LOWER_ENTRY";
      var plan = assessment(bid.trump());
      return plan.canCompete() ? "CEILING_" + plan.ceilingPoints()
          : "NO_ENTRY " + plan.reasons();
    });
    return accepted;
  }

  static int stage(Bid bid) {
    return bid.points() * 2 + (bid.trump() == Trump.NO_TRUMP ? 1 : 0);
  }

  /** 노기루에서도 독립 초구가 있는 두 문양 이상이 남아야 문양을 숨길 후보로 봅니다. */
  boolean hasNoTrumpExit(int points) {
    return genuine(new Bid(points, Trump.NO_TRUMP))
        && java.util.Arrays.stream(Suit.values())
            .filter(suit -> hand.ordinaryTopRunLength(suit, Trump.NO_TRUMP) > 0)
            .count() >= 2;
  }

  boolean hasIndependentBasicBid(Bid bid) {
    // 강한 자력 승리와 두 특수카드가 함께 있을 때만 정산 전의 응수 기본값을 확보합니다.
    return genuine(bid) && hasNoTrumpExit(bid.points())
        && hand.hasMighty(Trump.NO_TRUMP) && hand.hasJoker()
        && FlexibleNoTrumpOpening.ordinaryWins(hand) >= 4;
  }

  List<BidOffer> disguises(int points, List<BidOffer> legal) {
    if (disguisePercent(points) == 0 || !hasNoTrumpExit(points)
        || legal.stream().noneMatch(offer -> isGenuineSuitAt(offer, points))) {
      return List.of();
    }
    return legal.stream()
        .filter(offer -> offer.bid().points() == points && offer.bid().trump() != Trump.NO_TRUMP)
        .filter(offer -> !genuine(offer.bid()))
        .sorted(Comparator.comparingInt((BidOffer offer) -> hand.trumpCount(offer.bid().trump()))
            .thenComparing(offer -> assessment(offer.bid().trump()), BidAssessment.ROUTE_ORDER))
        .limit(MAX_DISGUISE_CANDIDATES)
        .toList();
  }

  private boolean isGenuineSuitAt(BidOffer offer, int points) {
    return offer.bid().points() == points && offer.bid().trump() != Trump.NO_TRUMP
        && genuine(offer.bid());
  }

  Optional<Bid> restoreDisguise(Bid awarded) {
    int points = awarded.points();
    if (awarded.trump() == Trump.NO_TRUMP || disguisePercent(points) == 0 || genuine(awarded)
        || !hasNoTrumpExit(points)
        || suits.stream().noneMatch(suit -> genuine(new Bid(points, suit.trump())))) {
      return Optional.empty();
    }
    return Optional.of(new Bid(points, Trump.NO_TRUMP));
  }

  static boolean smallLoss(List<? extends Number> genuine, List<? extends Number> disguised) {
    return genuine.size() >= MIN_PAIRED_DEALS
        && PairedSettlementComparison.lowerGainBound(genuine, disguised) >= -MAX_DISGUISE_LOSS;
  }

  // 정보 은폐의 이익까지 모의한 두 경로에서 모두 손해인 선택을 빈도 추첨으로 복구하지 않는다.
  static boolean dominated(List<? extends Number> direct, List<? extends Number> hidden) {
    return direct.size() >= MIN_PAIRED_DEALS && direct.size() == hidden.size()
        && PairedSettlementComparison.hasClearGain(hidden, direct);
  }

  static boolean mix(int points, int roll) {
    return roll < disguisePercent(points);
  }

  private static int disguisePercent(int points) {
    return switch (points) {
      case 15 -> FIFTEEN_DISGUISE_PERCENT;
      case 16 -> SIXTEEN_DISGUISE_PERCENT;
      case 17 -> SEVENTEEN_DISGUISE_PERCENT;
      default -> 0;
    };
  }
}
