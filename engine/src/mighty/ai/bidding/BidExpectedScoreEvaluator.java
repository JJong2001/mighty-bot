package mighty.ai.bidding;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ConcurrentHashMap;
import mighty.ai.evaluation.PreparedRoundEvaluator;

import static mighty.ai.evaluation.PreparedRoundEvaluator.createRound;
import static mighty.ai.evaluation.PreparedRoundEvaluator.scorePreparedBid;

import mighty.ai.preparation.PreparationPlan;
import mighty.ai.preparation.PreparationPlanner;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.PublicBid;
import mighty.game.deal.DeckFactory;
import mighty.game.round.RoundState;
import mighty.game.round.ChipEvaluation;
import mighty.model.Card;

/** 같은 손패의 공약 후보에 동일한 가상 배분을 사용해 한 판의 정산을 추정합니다. */
public final class BidExpectedScoreEvaluator {

  private static final int INITIAL_BIDDING_KITTIES = 10;
  private static final int EXPANDED_BIDDING_KITTIES = 100;
  private static final int BIDDING_DEALS_PER_KITTY = 10;
  // 첫 바닥 10묶음으로 계산한 평균 차의 95% 구간에 쓰는 t 임계값입니다.
  private static final double INITIAL_BIDDING_T_CRITICAL = 2.262;
  private static final Map<EvaluationKey, List<Double>> CACHE = new ConcurrentHashMap<>();
  private static final PreparedRoundEvaluator PREPARED = new PreparedRoundEvaluator();
  private static final Seat DECLARER = new Seat(0);
  private static final PreparationPlanner PREPARATION_PLANNER = new PreparationPlanner();

  private record EvaluationKey(String hand, Bid contract, int dealsPerKitty, ChipEvaluation.Frame scoring, boolean confirmed, List<PublicBid> auction, Map<String,String> options) {}

  static final class ScoreSamples {
    private final List<Double> kittySettlements;
    private final int dealsPerKitty;

    ScoreSamples(List<? extends Number> kittySettlements, int dealsPerKitty) {
      this.kittySettlements = kittySettlements.stream().map(Number::doubleValue).toList();
      this.dealsPerKitty = dealsPerKitty;
    }

    List<Double> kittySettlements() {
      return kittySettlements;
    }

    int dealsPerKitty() {
      return dealsPerKitty;
    }

    double mean() {
      return kittySettlements.stream()
              .mapToDouble(Number::doubleValue)
              .average()
              .orElse(Double.NEGATIVE_INFINITY)
          / dealsPerKitty;
    }

    boolean differenceIsUncertain(ScoreSamples other) {
      int count = kittySettlements.size();
      if (count != INITIAL_BIDDING_KITTIES
          || other.kittySettlements.size() != count
          || dealsPerKitty != other.dealsPerKitty) {
        return false;
      }
      // 같은 바닥패를 공유하는 10판은 한 묶음으로 보고, 같은 배분끼리 점수 차를 비교합니다.
      double sum = 0;
      double squares = 0;
      for (int i = 0; i < count; i++) {
        double difference = kittySettlements.get(i).doubleValue() - other.kittySettlements.get(i).doubleValue();
        sum += difference;
        squares += difference * difference;
      }
      double meanDifference = sum / count;
      double standardError =
          Math.sqrt(Math.max(0, squares - sum * meanDifference) / (count * (count - 1.0)));
      return Math.abs(meanDifference) <= INITIAL_BIDDING_T_CRITICAL * standardError;
    }
  }

  public double expectedDeclarerScore(BiddingHand hand, Bid contract) {
    try (var scoring = ChipEvaluation.roundOnly()) {
      return samples(hand, contract, 4, 8).mean();
    }
  }

  public double expectedConfirmedScore(BiddingHand hand, Bid contract, List<PublicBid> auction) {
    java.util.logging.Logger.getLogger("mighty.ai.contract").fine(
        () -> "BEFORE_KITTY rollout=" + contract);
    try (var scoring = ChipEvaluation.roundOnly()) {
      return samples(hand, contract, 4, 8, true, auction).mean();
    }
  }

  ScoreSamples initialBiddingSamples(BiddingHand hand, Bid contract) {
    return samples(hand, contract, INITIAL_BIDDING_KITTIES, BIDDING_DEALS_PER_KITTY);
  }

  ScoreSamples expandedBiddingSamples(BiddingHand hand, Bid contract) {
    return samples(hand, contract, EXPANDED_BIDDING_KITTIES, BIDDING_DEALS_PER_KITTY);
  }

  /** 실제로 본 13장을 고정하고, 버리기와 프렌드가 정해진 두 공약에 같은 상대 배분을 적용합니다. */
  public double expectedPreparedScore(Bid current, List<Card> seen, PreparationPlan preparation) {
    return PREPARED.evaluate(current, seen, preparation, List.of()).mean();
  }

  public double confirmedPreparedScore(Bid current, List<Card> seen, PreparationPlan preparation) {
    return PREPARED.confirmedMean(current, seen, preparation);
  }

  public double comparePreparedScores(
      Bid current, List<Card> seen, PreparationPlan candidate, PreparationPlan baseline) {
    return PREPARED.compare(current, seen, candidate, baseline);
  }

  private static ScoreSamples samples(
      BiddingHand hand, Bid contract, int kittyCount, int dealsPerKitty) {
    return samples(hand, contract, kittyCount, dealsPerKitty, false, List.of());
  }

  private static ScoreSamples samples(
      BiddingHand hand, Bid contract, int kittyCount, int dealsPerKitty, boolean confirmed,
      List<PublicBid> auction) {
    List<Card> own = DeckFactory.create().stream().filter(hand::contains).toList();
    // 육마 첫 입찰의 8장에는 오마의 10장 배분 대신 기존 패 평가를 사용합니다.
    if (own.size() != 10) {
      return new ScoreSamples(List.of(), dealsPerKitty);
    }
    String handKey = own.stream().map(Card::toCode).sorted().toList().toString();
    var key = new EvaluationKey(handKey, contract, dealsPerKitty, ChipEvaluation.cacheKey(), confirmed, List.copyOf(auction), mighty.ai.evaluation.EvaluationOptions.snapshot());
    if (CACHE.size() > 512) {
      CACHE.clear();
    }
    List<Double> totals = CACHE.getOrDefault(key, List.of());
    if (totals.size() < kittyCount) {
      // 장시간 가상 대국 중에는 다른 입찰 계산이 같은 캐시 키에서 대기하지 않게 합니다.
      Bid before = confirmed ? contract : sampledBeforeKitty(own, contract);
      var completed = evaluate(own, contract, before, auction, handKey.hashCode(), kittyCount,
          dealsPerKitty, totals, confirmed);
      totals = CACHE.merge(key, completed, (cached, trial) -> cached.size() >= trial.size() ? cached : trial);
    }
    return new ScoreSamples(totals.subList(0, kittyCount), dealsPerKitty);
  }

  private static List<Double> evaluate(
      List<Card> own,
      Bid contract,
      Bid before,
      List<PublicBid> auction,
      long seed,
      int kittyCount,
      int dealsPerKitty,
      List<Double> previous, boolean confirmed) {
    Random random = new Random(seed);
    List<Card> unseen = DeckFactory.create().stream().filter(card -> !own.contains(card)).toList();
    List<Double> totals = new ArrayList<>(previous);
    for (int kittySample = 0; kittySample < kittyCount; kittySample++) {
      if (Thread.currentThread().isInterrupted()) throw new CancellationException();
      List<Card> pool = new ArrayList<>(unseen);
      Collections.shuffle(pool, random);
      List<Card> kitty = List.copyOf(pool.subList(0, 3));
      List<Card> opponentPool = pool.subList(3, pool.size());
      List<List<Card>> opponentDeals = new ArrayList<>(dealsPerKitty);
      for (int deal = 0; deal < dealsPerKitty; deal++) {
        List<Card> shuffledOpponents = new ArrayList<>(opponentPool);
        Collections.shuffle(shuffledOpponents, random);
        opponentDeals.add(shuffledOpponents);
      }
      // 이미 계산한 바닥의 난수 순서만 재현하고 대국은 새 바닥부터 이어갑니다.
      if (kittySample >= previous.size()) {
        try (var scoring = ChipEvaluation.synthetic()) {
          totals.add(evaluateKitty(own, contract, before, auction, kitty, opponentPool, opponentDeals, confirmed));
        }
      }
    }
    return List.copyOf(totals);
  }

  private static double evaluateKitty(
      List<Card> own,
      Bid contract,
      Bid before,
      List<PublicBid> auction,
      List<Card> kitty,
      List<Card> opponentPool,
      List<List<Card>> opponentDeals, boolean confirmed) {
    RoundState preparationRound = createRound(own, contract, kitty, opponentPool, auction);
    PreparedRoundEvaluator.ResolvedPreparation preparation;
    try (var immediate = ChipEvaluation.roundOnly()) {
      var plan = sampledPreparation(preparationRound, contract, before, confirmed);
      preparation = PreparedRoundEvaluator.resolvePreparation(preparationRound, plan);
    }
    double totalSettlement = 0;
    for (List<Card> opponents : opponentDeals) {
      RoundState round = createRound(own, contract, kitty, opponents, auction);
      if (!before.equals(contract)) {
        round.reviseContract(DECLARER, before);
      }
      round.takeKitty(DECLARER);
      try (var draw = ChipEvaluation.withDraw(opponents, kitty)) {
        totalSettlement += scorePreparedBid(round, preparation);
      }
    }
    return totalSettlement;
  }

  private static final int REBID_CONVERSION_PAIRS = 6;
  private record ConversionKey(List<Card> hand, Bid awarded, List<Bid> routes,
      List<PublicBid> auction, ChipEvaluation.Frame ledger, boolean contextual, boolean friendEntry, Map<String,String> options) {}
  private static final Map<ConversionKey, Bid> CONVERSION_CACHE = new ConcurrentHashMap<>();

  static Bid bestRebidConversion(BiddingHand hand, Bid awarded, List<Bid> routes,
      List<PublicBid> auction) {
    var own = DeckFactory.create().stream().filter(hand::contains).toList();
    var existing = ChipEvaluation.current();
    if (existing != null && existing.table().active().size() != 5) return routes.get(0);
    try (var roundOnly = ChipEvaluation.roundOnly()) {
      var key = new ConversionKey(own, awarded, List.copyOf(routes), List.copyOf(auction),
          ChipEvaluation.cacheKey(), AuctionDealWeights.contextualEnabled(),
          Boolean.getBoolean(mighty.ai.preparation.PreparationPlanner.FRIEND_ENTRY_PLANNING), mighty.ai.evaluation.EvaluationOptions.snapshot());
      if (CONVERSION_CACHE.size() > 256) CONVERSION_CACHE.clear();
      return CONVERSION_CACHE.computeIfAbsent(key, BidExpectedScoreEvaluator::compareConversions);
    }
  }

  private static Bid compareConversions(ConversionKey key) {
    var rng = new Random(java.util.Objects.hash("before-kitty-16NT", key.hand(), key.auction()));
    var pool = new ArrayList<>(DeckFactory.create());
    pool.removeAll(key.hand());
    var deals = new ArrayList<Map<Seat, List<Card>>>();
    var allocations = new ArrayList<List<Card>>();
    for (int i = 0; i < REBID_CONVERSION_PAIRS; i++) {
      Collections.shuffle(pool, rng);
      allocations.add(List.copyOf(pool));
      var table = new java.util.HashMap<Seat, List<Card>>();
      table.put(DECLARER, key.hand());
      for (int seat = 1; seat < 5; seat++) {
        int offset = 3 + (seat - 1) * 10;
        table.put(new Seat(seat), List.copyOf(pool.subList(offset, offset + 10)));
      }
      deals.add(Map.copyOf(table));
    }
    var weights = AuctionDealWeights.hybridFrom(key.auction(), DECLARER)
        .softenedWeights(deals).probabilities();
    var scores = new java.util.LinkedHashMap<Bid, List<Double>>();
    var blocked = new java.util.HashSet<Bid>();
    boolean revised = Boolean.parseBoolean(key.options().get(NoTrumpRebidRevised.PROPERTY));
    for (var route : key.routes()) {
      var samples = new ArrayList<Double>();
      for (int i = 0; i < allocations.size(); i++) {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException();
        var allocation = allocations.get(i);
        var kitty = allocation.subList(0, 3);
        var opponents = allocation.subList(3, 43);
        try (var synthetic = ChipEvaluation.synthetic();
            var draw = ChipEvaluation.withDraw(opponents, kitty)) {
          var round = createRound(key.hand(), key.awarded(), kitty, opponents, key.auction());
          if (!route.equals(key.awarded())) round.reviseContract(DECLARER, route);
          round.takeKitty(DECLARER);
          var view = round.discardView(DECLARER);
          var plan = PREPARATION_PLANNER.chooseSampled(view, round.contractHistory());
          plan = PREPARATION_PLANNER.withOptionalNoTrumpPlans(view, round.contractHistory(), plan, true);
          double score = PreparedRoundEvaluator.playPreparedConversionTrial(round, plan).settlement();
          if (revised && !route.equals(key.awarded())) {
            var result = round.result().orElseThrow();
            if (result.teamPoints() <= result.contract().points() - 10
                && mighty.ai.evaluation.MainSuitRisk.collapsed(result, round.history())) {
              blocked.add(route);
            }
          }
          samples.add(score * weights.get(i) * allocations.size());
        }
      }
      scores.put(route, List.copyOf(samples));
    }
    Bid best = key.routes().get(0);
    for (var route : key.routes().subList(1, key.routes().size())) {
      if (!blocked.contains(route)
          && mighty.ai.evaluation.PairedSettlementComparison.hasClearGain(scores.get(best), scores.get(route))) {
        best = route;
      }
    }
    return best;
  }

  static Bid sampledBeforeKitty(List<Card> own, Bid contract) {
    return PreparationPlanner.beforePublicBid(
            BiddingHand.from(own), contract, contract, DECLARER, List.of())
        .orElse(contract);
  }

  static PreparationPlan sampledPreparation(RoundState round, Bid contract, Bid before) {
    return sampledPreparation(round, contract, before, false);
  }

  private static PreparationPlan sampledPreparation(
      RoundState round, Bid contract, Bid before, boolean confirmed) {
    if (!before.equals(contract)) {
      round.reviseContract(DECLARER, before);
    }
    round.takeKitty(DECLARER);
    var view = round.discardView(DECLARER);
    return confirmed ? PREPARATION_PLANNER.chooseSampledConfirmed(view, round.contractHistory())
        : PREPARATION_PLANNER.chooseSampled(view, round.contractHistory());
  }
}
