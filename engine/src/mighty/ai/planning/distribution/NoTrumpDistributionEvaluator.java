package mighty.ai.planning.distribution;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import mighty.ai.bidding.BiddingHand;
import mighty.ai.planning.NoTrumpOpeningPlan;
import mighty.ai.planning.NoTrumpOpeningPlanner;
import mighty.ai.planning.NoTrumpPlanner;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.model.*;

/**
 * 미확인 카드를 지정 프렌드의 나머지 9장과 야당의 각 10장에 함께 배분합니다. 가상 배분의 문양 통제 경로를 평가하며, 지정 카드 외의 친구 카드도 여당 승리로 셉니다.
 * 실제 상대 패는 입력받지 않으며 확률은 유한 표본의 운영 경로 추정치입니다.
 */
public final class NoTrumpDistributionEvaluator {

  private static final int SAMPLES = 256;
  private static final Map<String, NoTrumpDistribution> CACHE = new ConcurrentHashMap<>();

  private NoTrumpDistributionEvaluator() {}

  public static NoTrumpDistribution evaluate(
      BiddingHand hand, Collection<? extends Card> excluded, Card called) {
    return evaluate(
        hand,
        excluded,
        called,
        NoTrumpOpeningPlanner.forCandidate(hand, excluded, called, 0, List.of()));
  }

  /** 풀 인상에서는 실제로 공개할 초구와 프렌드의 승인 기준을 검사합니다. */
  public static Optional<NoTrumpDistribution> fullUpgradeEvidence(
      BiddingHand hand, Collection<? extends Card> excluded, NoTrumpOpeningPlan plan) {
    if (plan.selection() == SpecialFriend.NONE) {
      var distribution = evaluateSolo(hand, excluded);
      return soloCeiling(distribution) == Bid.MAX_POINTS
          ? Optional.of(distribution) : Optional.empty();
    }
    var called =
        plan.selection() instanceof CardFriend friend
            ? friend.card()
            : mighty.game.rule.Rules.mighty(Trump.NO_TRUMP);
    var distribution = evaluate(hand, excluded, called, plan);
    return qualifyingContract(hand, new Support(called, distribution, plan)) == Bid.MAX_POINTS
        ? Optional.of(distribution) : Optional.empty();
  }

  private static NoTrumpDistribution evaluate(
      BiddingHand hand, Collection<? extends Card> excluded, Card called, NoTrumpOpeningPlan plan) {
    List<Card> own = DeckFactory.create().stream().filter(hand::contains).toList();
    if (!hand.hasMighty(Trump.NO_TRUMP)
        && !hand.hasJoker()
        && !mighty.ai.planning.NoTrumpPlanner.withFriend(hand, excluded, called).available()) {
      return new NoTrumpDistribution(SAMPLES, 0, 0, 0, 0, 0, 0, 0);
    }
    if (own.size() != 10 || excluded.size() > 3 || excluded.contains(called)) {
      return new NoTrumpDistribution(0, 0, 0, 0, 0, 0, 0, 0);
    }
    String dealKey =
        own.stream().map(Card::toCode).toList()
            + "/"
            + excluded.stream().map(Card::toCode).sorted().toList()
            + "/"
            + called.toCode();
    if (CACHE.size() > 512) {
      CACHE.clear();
    }
    String key = dealKey + "/" + plan;
    long seed = excluded.size() == 3 ? sharedSeed(own, excluded) : dealKey.hashCode();
    return CACHE.computeIfAbsent(key, k -> evaluate(own, excluded, plan.selection(), seed, plan));
  }

  public static NoTrumpDistribution evaluateSolo(
      BiddingHand hand, Collection<? extends Card> excluded) {
    List<Card> own = DeckFactory.create().stream().filter(hand::contains).toList();
    if (own.size() != 10 || excluded.size() > 3) {
      return new NoTrumpDistribution(0, 0, 0, 0, 0, 0, 0, 0);
    }
    if (CACHE.size() > 512) {
      CACHE.clear();
    }
    String key =
        own.stream().map(Card::toCode).toList()
            + "/"
            + excluded.stream().map(Card::toCode).sorted().toList()
            + "/solo";
    return CACHE.computeIfAbsent(
        key,
        k ->
            evaluate(
                own,
                excluded,
                SpecialFriend.NONE,
                excluded.size() == 3 ? sharedSeed(own, excluded) : k.hashCode(),
                new NoTrumpOpeningPlan(
                    SpecialFriend.NONE,
                    Optional.empty(),
                    Optional.empty(),
                    excluded.size() == 3,
                    false,
                    NoTrumpOpeningPlan.Purpose.DEFER)));
  }

  private static long sharedSeed(List<Card> own, Collection<? extends Card> excluded) {
    return (own.stream().map(Card::toCode).toList().toString()
            + "/"
            + excluded.stream().map(Card::toCode).sorted().toList())
        .hashCode();
  }

  public static int soloCeiling(NoTrumpDistribution distribution) {
    if (distribution.samples() == 0) return 0;
    if (distribution.twentyRate() >= 0.60) {
      return 20;
    }
    if (distribution.nineteenWins() >= distribution.samples() * 0.80) {
      return 19;
    }
    if (distribution.eighteenWins() >= distribution.samples() * 0.80) {
      return 18;
    }
    return 0;
  }

  public record Support(Card friend, NoTrumpDistribution distribution, NoTrumpOpeningPlan plan) {}

  public static Support bestSupport(BiddingHand hand, Collection<? extends Card> excluded) {
    return bestSupport(hand, excluded, 0);
  }

  public static Support bestSupport(
      BiddingHand hand, Collection<? extends Card> excluded, int contractPoints) {
    return bestSupport(hand, excluded, contractPoints, List.of());
  }

  public static Support bestSupport(
      BiddingHand hand,
      Collection<? extends Card> excluded,
      int contractPoints,
      List<Bid> history) {
    if (contractPoints == 15 || contractPoints == 16) {
      var tumble =
          mighty.ai.planning.TumbleNoTrumpPlan.find(
              hand, excluded, new Bid(contractPoints, Trump.NO_TRUMP));
      if (tumble.isPresent()) {
        var called = tumble.get().friend();
        var plan =
            NoTrumpOpeningPlanner.forCandidate(hand, excluded, called, contractPoints, history);
        return new Support(called, evaluate(hand, excluded, called, plan), plan);
      }
    }
    return mighty.ai.planning.NoTrumpPlanner.supportCandidates(hand, excluded).stream()
        .map(
            card -> {
              var plan =
                  NoTrumpOpeningPlanner.forCandidate(hand, excluded, card, contractPoints, history);
              return new Support(card, evaluate(hand, excluded, card, plan), plan);
            })
        // 자력 주력을 소모하기 전에 다른 문양의 상위를 연결하는 의존 관계를 먼저 충족합니다.
        .max(
            Comparator.<Support>comparingInt(s -> s.plan().connectionBeforeRun() ? 1 : 0)
                .thenComparingInt(
                    s ->
                        contractPoints == 0
                            ? qualifyingContract(hand, s)
                            : qualifyingContract(hand, s) >= contractPoints ? 1 : 0)
                // 반환까지 평가한 초구프가 풀 조건을 충족하면 그 수순을 준비 단계에서도 사용합니다.
                .thenComparingInt(
                    s ->
                        (contractPoints == 0 || contractPoints == 20)
                                && hand.contains(s.friend())
                                && mighty.ai.planning.NoTrumpPlanner.openingFriendReturn(hand)
                                    .isPresent()
                                && qualifyingContract(hand, s) == 20
                            ? 1
                            : 0)
                .thenComparingInt(
                    s ->
                        winsAt(
                            s.distribution(),
                            contractPoints == 0 ? qualifyingContract(hand, s) : contractPoints))
                .thenComparingDouble(s -> s.distribution().meanPoints())
                .thenComparingInt(s -> hand.contains(s.friend()) ? 1 : 0))
        .orElseThrow();
  }

  /** 최종 노기루 준비에서 기존 프렌드와 콜 승격 후보를 같은 열 장으로 비교합니다. */
  public static FriendSelection bestSupport(
      BiddingHand hand,
      Collection<? extends Card> excluded,
      Bid contract,
      List<Bid> history,
      FriendSelection retained) {
    if (contract.trump() != Trump.NO_TRUMP) {
      return retained;
    }
    var promotions = NoTrumpPlanner.clubCallPromotions(hand, excluded);
    boolean lowFirstTrick = contract.points() >= 15 && contract.points() <= 16
        && NoTrumpPlanner.lowOpeningFriendReturn(hand, excluded).isPresent();
    if (promotions.isEmpty() && !lowFirstTrick) {
      return retained;
    }
    var matching = new HashMap<Card, NoTrumpPlanner.ClubCallPromotion>();
    promotions.forEach(promotion -> matching.put(promotion.friend(), promotion));
    Set<FriendSelection> candidates = new LinkedHashSet<>();
    candidates.add(retained);
    if (lowFirstTrick) {
      candidates.add(SpecialFriend.FIRST_TRICK);
    }
    NoTrumpPlanner.supportCandidates(hand, excluded, promotions).stream()
        .filter(matching::containsKey)
        .map(CardFriend::new)
        .forEach(candidates::add);
    if (candidates.size() == 1) {
      return retained;
    }
    return candidates.stream()
        .map(selection -> prepareSupport(hand, excluded, contract, history, matching, selection))
        // 공약 충족 판정이 같은 후보끼리 승격을 별도 지표로 비교합니다.
        // 가상 대국에서 얻은 점수에는 승격 점수를 더하지 않습니다.
        .max(
            Comparator.comparing(PreparedSupport::qualifies)
                .thenComparingInt(PreparedSupport::promotedPoints)
                .thenComparingInt(PreparedSupport::promotedCards)
                .thenComparingInt(PreparedSupport::topCards)
                .thenComparingInt(PreparedSupport::wins)
                .thenComparingDouble(PreparedSupport::mean))
        .orElseThrow()
        .selection();
  }

  private static PreparedSupport prepareSupport(
      BiddingHand hand,
      Collection<? extends Card> excluded,
      Bid contract,
      List<Bid> history,
      Map<Card, NoTrumpPlanner.ClubCallPromotion> promotions,
      FriendSelection selection) {
    int points = contract.points();
    if (selection == SpecialFriend.NONE) {
      var solo = evaluateSolo(hand, excluded);
      return new PreparedSupport(
          selection, soloCeiling(solo) >= points, 0, 0, 0, winsAt(solo, points), solo.meanPoints());
    }
    var called =
        selection instanceof CardFriend friend
            ? friend.card()
            : mighty.game.rule.Rules.mighty(Trump.NO_TRUMP);
    var plan = NoTrumpOpeningPlanner.plan(hand, excluded, selection, points, history);
    var distribution = evaluate(hand, excluded, called, plan);
    var promotion = promotions.get(called);
    return new PreparedSupport(
        selection,
        qualifyingContract(hand, new Support(called, distribution, plan)) >= points,
        promotion == null ? 0 : promotion.promotedPoints(),
        promotion == null ? 0 : promotion.promoted().size(),
        promotion == null ? 0 : promotion.topCards(),
        winsAt(distribution, points),
        distribution.meanPoints());
  }

  private record PreparedSupport(
      FriendSelection selection,
      boolean qualifies,
      int promotedPoints,
      int promotedCards,
      int topCards,
      int wins,
      double mean) {}

  public static int qualifyingContract(BiddingHand hand, Support support) {
    var distribution = support.distribution();
    if (hand.contains(support.friend())
        && mighty.ai.planning.NoTrumpPlanner.openingFriendReturn(hand).isPresent()
        && distribution.twentyRate() >= 0.50
        && distribution.seventeenRate() >= 0.80) {
      int failures = distribution.samples() - distribution.twentyWins();
      double failureLoss =
          failures == 0 ? 0 : (20 - distribution.meanPoints()) * distribution.samples() / failures;
      // 실패한 배분에서도 대체로 한 구의 손실에 그치는 반환 경로는 풀을 검토합니다.
      if (failureLoss <= 4.5) {
        return 20;
      }
    }
    if (distribution.twentyRate() >= 0.60) {
      return 20;
    }
    if (distribution.seventeenRate() >= 0.70) {
      return 17;
    }
    if (distribution.sixteenRate() >= 0.65
        && distribution.meanPoints() >= 16
        && (mighty.ai.planning.NoTrumpPlanner.splitControl(hand, support.friend())
            || hasIndependentFriendTrick(hand, support.friend()))) {
      return 16;
    }
    return 0;
  }

  /** 자력 주력과 별도 프렌드 한 구로 곱노를 도전 후보에 넣되, 입찰에서 손익을 비교합니다. */
  public static boolean canChallengeSeventeen(BiddingHand hand, Support support) {
    return support.distribution().seventeenRate() >= 0.50
        && hasIndependentFriendTrick(hand, support.friend());
  }

  private static boolean hasIndependentFriendTrick(BiddingHand hand, Card friend) {
    var mightyCard = mighty.game.rule.Rules.mighty(Trump.NO_TRUMP);
    boolean complementarySpecial =
        friend instanceof Joker && hand.hasMighty(Trump.NO_TRUMP) && !hand.hasJoker()
            || friend.equals(mightyCard) && hand.hasJoker() && !hand.hasMighty(Trump.NO_TRUMP);
    if (!complementarySpecial) {
      return false;
    }
    // 주공이 연속 탑으로 주력을 끝까지 돌리고, 다른 문양에서도 일반 카드로 선을 잡습니다.
    // 지정 특수카드는 주력의 빈 서열을 메우는 대신 별도 승리에 쓸 수 있습니다.
    return Arrays.stream(Suit.values())
        .anyMatch(
            main -> {
              int run = hand.ordinaryTopRunLength(main, Trump.NO_TRUMP);
              return run >= 4
                  && run == hand.ordinaryHolding(main, Trump.NO_TRUMP).size()
                  && Arrays.stream(Suit.values())
                      .anyMatch(
                          other ->
                              other != main
                                  && hand.ordinaryTopRunLength(other, Trump.NO_TRUMP) > 0);
            });
  }

  private static int winsAt(NoTrumpDistribution distribution, int points) {
    return switch (points) {
      case 15 -> distribution.fifteenWins();
      case 16 -> distribution.sixteenWins();
      case 18 -> distribution.eighteenWins();
      case 19 -> distribution.nineteenWins();
      case 20 -> distribution.twentyWins();
      default -> distribution.seventeenWins();
    };
  }

  /** Short, deterministic draw from the same distribution as final preparation.
   * Never inspect the bidding simulator's actual opponent hands. */
  public static Optional<NoTrumpDistribution> sampledLine(List<Card> kept, List<Card> buried,
      NoTrumpOpeningPlan plan, Suit primary) {
    if (kept.size() != 10 || buried.size() != 3) return Optional.empty();
    var own = DeckFactory.create().stream().filter(kept::contains).toList();
    if (NoTrumpPlanner.signallingSuit(BiddingHand.from(own)) != primary) return Optional.empty();
    var result = evaluate(own, buried, plan.selection(), sharedSeed(own, buried), plan, 32);
    return result.lineStats().samples() == result.samples() && result.samples() > 0
        ? Optional.of(result) : Optional.empty();
  }

  private static NoTrumpDistribution evaluate(
      List<Card> own, Collection<? extends Card> excluded, FriendSelection selection,
      long seed, NoTrumpOpeningPlan plan) {
    return evaluate(own, excluded, selection, seed, plan, SAMPLES);
  }

  private static NoTrumpDistribution evaluate(
      List<Card> own,
      Collection<? extends Card> excluded,
      FriendSelection selection,
      long seed,
      NoTrumpOpeningPlan plan, int samples) {
    Random random = new Random(seed);
    int fifteen = 0, sixteen = 0, seventeen = 0, eighteen = 0, nineteen = 0, twenty = 0, total = 0;
    int clean = 0, one = 0, multiple = 0, direct = 0, side = 0;
    Card called = selection instanceof CardFriend friend ? friend.card() : own.get(0);
    var hand = BiddingHand.from(own);
    var returnSuit = plan.returnSuit();
    if (selection == SpecialFriend.FIRST_TRICK && plan.opening().isEmpty()) {
      return new NoTrumpDistribution(0, 0, 0, 0, 0, 0, 0, 0);
    }
    Suit main = mighty.ai.planning.NoTrumpPlanner.signallingSuit(hand);
    var control = mighty.ai.planning.NoTrumpControlPlan.analyze(own, excluded, main);
    for (int index = 0; index < samples; index++) {
      if (Thread.currentThread().isInterrupted()) {
        throw new java.util.concurrent.CancellationException();
      }
      var deal =
          excluded.size() == 3
              ? ConditionalDeal.sampleKnownBuried(own, excluded, selection, random)
              : ConditionalDeal.sample(own, excluded, selection, index, random);
      // 바닥 전에는 열 장이 바뀔 수 있어 일반 지정프의 초구를 확정 수순으로 소비하지 않습니다.
      // 초구프는 승자에 따라 소속 자체가 정해지므로 예비 평가에서도 초구가 필요합니다.
      if (plan.purpose() != NoTrumpOpeningPlan.Purpose.RUN_PRIMARY
          && plan.opening().isPresent()
          && (plan.finalHand() || selection == SpecialFriend.FIRST_TRICK)) {
        deal = deal.afterOpening(plan.opening().get());
      }
      var line = excluded.size() == 3
          ? ControlRoute.longLine(deal, plan, control) : Optional.<ControlRoute.LineOutcome>empty();
      int lost;
      if (line.isPresent()) {
        var result = line.get();
        lost = result.lostPoints();
        if (result.mainLosses() == 0) clean++;
        else if (result.mainLosses() == 1) one++;
        else multiple++;
        if (result.returned()) direct++;
        if (result.sideEntry()) side++;
      } else if (selection == SpecialFriend.FIRST_TRICK && returnSuit.isPresent()) {
        lost = ControlRoute.openingReturnLoss(
            deal, main, returnSuit.get(), hand.ordinaryTopRunLength(main, Trump.NO_TRUMP));
      } else {
        lost = ControlRoute.pointsLost(deal, called, plan, control);
      }
      int points = Math.max(0, 20 - lost);
      total += points;
      if (lost <= 5) {
        fifteen++;
      }
      if (lost <= 4) {
        sixteen++;
      }
      if (lost <= 3) {
        seventeen++;
      }
      if (lost <= 2) {
        eighteen++;
      }
      if (lost <= 1) {
        nineteen++;
      }
      if (lost == 0) {
        twenty++;
      }
    }
    return new NoTrumpDistribution(
        samples, sixteen, seventeen, twenty, (double) total / samples, eighteen, nineteen, fifteen,
        new NoTrumpDistribution.LineStats(clean, one, multiple, direct, side));
  }
}
