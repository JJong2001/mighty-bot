package mighty.ai.bidding;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.LongConsumer;
import mighty.ai.evaluation.PairedSettlementComparison;
import mighty.ai.evaluation.MainSuitRisk;
import mighty.ai.planning.BidderSupportPlan;
import mighty.ai.planning.HighNoTrumpPlan;
import mighty.ai.planning.NoTrumpPlanner;
import mighty.ai.preparation.PreparationPlanner;
import mighty.application.round.RoundService;
import mighty.game.GameMode;
import mighty.game.GamePhase;
import mighty.game.PlayOrder;
import mighty.game.Seat;
import mighty.game.TableLayout;
import mighty.game.TrickNumber;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.SpecialFriend;
import mighty.game.friend.CardFriend;
import mighty.game.friend.FriendSelection;
import mighty.game.observation.FriendView;
import mighty.game.observation.BiddingView;
import mighty.game.round.RoundResult;
import mighty.game.round.ChipEvaluation;
import mighty.game.round.RoundState;
import mighty.game.rule.Rules;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.Rank;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** 공개 입찰을 설명하는 가상 패에서 패스·맞기루·다른 공약의 내 명목 정산점을 짝지어 비교합니다. */
public final class ContestedSuitAuction {

  private static final int DEALS = 32;
  private static final int DRAW_LIMIT = 64;
  private static final int FRIEND_DEALS = 8;
  private static final int CONTEST_SCREEN_PER_PROFILE = 3;
  private static final int CONTEST_MAX_PER_PROFILE = 6;
  private static final int CONTEST_DRAW_LIMIT = 768;
  private static final int NAMED_COUNTER_MIN_PAIRS = 6;
  private static final int NAMED_COUNTER_MAX_PAIRS = 12;
  private static final long EXTRA_MAX_NANOS = 750_000_000L;
  private static final long FIRST_OPENING_MAX_NANOS = 3_000_000_000L;
  private static final long FIRST_CONTEST_MAX_NANOS = 6_000_000_000L;

  private record FriendComparison(FriendView view, BidderSupportPlan plan, FriendSelection usual, ChipEvaluation.Frame scoring, java.util.Map<String,String> options) {}

  // 준비 단계와 실제 지정 단계가 동일한 관측을 사용하면 짝지은 대국을 다시 열지 않습니다.
  private static final Map<FriendComparison, FriendSelection> FRIEND_CACHE =
      new java.util.concurrent.ConcurrentHashMap<>();

  private ContestedSuitAuction() {}

  enum BidProfile {
    GENUINE,
    WEAK,
    HIDDEN_SUIT
  }

  record StandingComparison(
      BiddingAction choice, Map<BidProfile, Map<BiddingAction, Estimate>> byProfile) {}

  private record CompletedDeal(
      Map<Seat, List<Card>> hands, List<Card> kitty, Map<BiddingAction, AuctionOutcome> outcomes) {}

  private static final PreparationPlanner SAMPLED_PREPARATION = new PreparationPlanner();

  record DisguiseTrial(AuctionOutcome uncontested, AuctionOutcome contested) {}

  static List<BidOffer> raiseOffers(
      BiddingView view, BiddingHand hand, PublicBid standing, List<BidOffer> legal) {
    var bid = ((BidOffer) standing.action()).bid();
    var lowest = new EnumMap<Trump, BidOffer>(Trump.class);
    legal.stream()
        .filter(offer -> bid.points() != 15 || offer.bid().points() == 16)
        .filter(offer -> {
          var trump = offer.bid().trump();
          if (trump == Trump.NO_TRUMP) {
            return FlexibleNoTrumpOpening.ordinaryWins(hand) >= 3
                && (hand.hasMighty(trump) || hand.hasJoker());
          }
          var shape = CandidateResources.from(hand, trump);
          if (isSuitedFifteen(bid) && offer.bid().points() == 16
              && !supportsInitialSuitedSixteen(hand, offer.bid())) {
            return shape.length() >= 3 && SuitBidEvaluator.hasSupplementalControl(shape);
          }
          return SuitBidEvaluator.assess(shape).canCompete()
              || shape.length() >= 3
                  && (shape.has(Rank.ACE) || shape.has(Rank.KING))
                  && (shape.hasSideOpening() || shape.mighty()
                      || shape.joker() && shape.length() >= 5);
        })
        .forEach(offer -> lowest.merge(
            offer.bid().trump(), offer,
            (a, b) -> a.bid().points() <= b.bid().points() ? a : b));
    var offers = new LinkedHashSet<>(lowest.values());
    if (bid.points() >= 16) {
      var support = BidderSupportPlan.find(hand, view.self(), view.bidding().history());
      addSpecialOffers(hand, legal, bid, singletonAceDefense(hand, bid), support, offers);
    }
    return List.copyOf(offers);
  }

  /** 바닥 전 평가가 같은 높이의 실제 문양과 합법 복원 경로를 가진 위장 문양을 구분합니다. */
  static List<BidOffer> sameHeightDisguiseOffers(
      BiddingHand hand, int points, List<BidOffer> legal) {
    var policy = new FirstBidPolicy(hand);
    var disguised = policy.disguises(points, legal);
    if (disguised.isEmpty()) return List.of();
    var candidates = new ArrayList<>(legal.stream()
        .filter(offer -> offer.bid().points() == points && offer.bid().trump() != Trump.NO_TRUMP)
        .filter(offer -> policy.genuine(offer.bid()))
        .toList());
    candidates.addAll(disguised);
    return List.copyOf(candidates);
  }

  static StandingComparison evaluateStanding(
      BiddingView view,
      PublicBid standing,
      List<BidOffer> alternatives,
      AtomicReference<BiddingAction> fallback,
      long deadline) {
    return evaluateStanding(view, standing, alternatives, fallback, deadline, ignored -> {});
  }

  static StandingComparison evaluateStanding(
      BiddingView view, PublicBid standing, List<BidOffer> alternatives,
      AtomicReference<BiddingAction> fallback, long deadline, LongConsumer shorten) {
    return evaluateStanding(view, standing, alternatives, fallback, deadline, shorten, false);
  }

  static StandingComparison evaluateDefense(
      BiddingView view, PublicBid standing, List<BidOffer> alternatives,
      AtomicReference<BiddingAction> fallback, long deadline, LongConsumer shorten) {
    return evaluateDefense(view, standing, alternatives, fallback, deadline, shorten, false);
  }

  static StandingComparison evaluateDefense(
      BiddingView view, PublicBid standing, List<BidOffer> alternatives,
      AtomicReference<BiddingAction> fallback, long deadline, LongConsumer shorten,
      boolean noTrumpRebidPaths) {
    long budget = noTrumpRebidPaths ? 10_000_000_000L : FIRST_CONTEST_MAX_NANOS;
    long stop = Boolean.getBoolean("mighty.verification.fixedAuctionSample") ? deadline
        : Math.min(deadline, System.nanoTime() + budget);
    shorten.accept(stop);
    return evaluateStanding(view, standing, alternatives, fallback, stop, shorten, true);
  }

  static StandingComparison evaluateNamedKingCounter(
      BiddingView view, PublicBid standing, List<BidOffer> alternatives,
      AtomicReference<BiddingAction> fallback, long deadline, LongConsumer shorten) {
    long stop = Math.min(deadline, System.nanoTime() + FIRST_CONTEST_MAX_NANOS);
    shorten.accept(stop);
    return evaluateStanding(view, standing, alternatives, fallback, stop, shorten, true, true);
  }

  private static StandingComparison evaluateStanding(
      BiddingView view, PublicBid standing, List<BidOffer> alternatives,
      AtomicReference<BiddingAction> fallback, long deadline, LongConsumer shorten, boolean defense) {
    return evaluateStanding(view, standing, alternatives, fallback, deadline, shorten, defense, false);
  }

  private static StandingComparison evaluateStanding(
      BiddingView view, PublicBid standing, List<BidOffer> alternatives,
      AtomicReference<BiddingAction> fallback, long deadline, LongConsumer shorten, boolean defense, boolean namedKingCounter) {
    long start = System.nanoTime();
    AuctionDiagnostics.count(AuctionDiagnostics.Counter.BASE_CANDIDATES, alternatives.size() + 1);
    var seats = view.bidding().participants().seats();
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, seats), Set.copyOf(seats));
    var bid = ((BidOffer) standing.action()).bid();
    var pool =
        new ArrayList<>(DeckFactory.create().stream().filter(c -> !view.hand().contains(c)).toList());
    var random = new Random(view.hand().stream().map(Card::toCode).sorted().toList().hashCode());
    var completed = new ArrayList<CompletedDeal>();
    boolean revised = defense && NoTrumpRebidRevised.atDecision(view, standing).isPresent();
    var base = bid.points() <= 16 || revised
        ? evaluateEarly(view, standing, alternatives, fallback, deadline, order, pool, random,
            completed, false, Optional.empty(), defense, namedKingCounter)
        : evaluateHigher(view, standing, alternatives, fallback, deadline, order, pool, random, completed);
    if (namedKingCounter || revised || (defense && BiddingHand.from(view.hand()).hasJoker())
        || completed.size() < CONTEST_SCREEN_PER_PROFILE || deadline - System.nanoTime() <= 0) {
      return base;
    }
    return compareRebids(view, alternatives, base, completed, order, fallback, deadline, start,
        shorten, null, false, defense);
  }

  static BiddingAction evaluateFirst(
      BiddingView view, List<BidOffer> offers, Optional<BidOffer> kittyDevelopment, FirstBidPolicy policy,
      AtomicReference<BiddingAction> fallback, long deadline, LongConsumer shorten,
      boolean allowDisguise) {
    long start = System.nanoTime();
    var seats = view.bidding().participants().seats();
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, seats), Set.copyOf(seats));
    var pool = new ArrayList<>(DeckFactory.create().stream()
        .filter(card -> !view.hand().contains(card)).toList());
    var random = new Random(view.hand().stream().map(Card::toCode).sorted().toList().hashCode());
    var legal = LegalBiddingActions.bidAndPassActions(view.bidding());
    boolean passAllowed = legal.contains(BidPass.INSTANCE);
    var standing = view.bidding().highestBid().orElse(null);
    boolean uncontested = standing == null || ((BidOffer) standing.action()).bid().points() < 15;
    if (uncontested && !offers.isEmpty()) {
      var basic = offers.get(0);
      publish(fallback, basic, AuctionDiagnostics.Choice.BASELINE, Map.of());
      // 첫 선언은 기존의 즉답을 기본값으로 남긴 뒤 짧은 예산에서만 대국을 더 비교합니다.
      if (offers.size() == 1 && kittyDevelopment.isEmpty()) return basic;
    } else if (!offers.isEmpty() && policy.hasIndependentBasicBid(offers.get(0).bid())) {
      // 충분한 자력 경로를 가진 진짜 후보만 기본값으로 남깁니다. 경계 패는 기본 패스를 유지합니다.
      publish(fallback, offers.get(0), AuctionDiagnostics.Choice.BASELINE, Map.of());
    }
    var alternatives = new LinkedHashSet<>(offers);
    if (kittyDevelopment.isPresent() && fallback.get() instanceof BidOffer basic) {
      alternatives.add(basic);
    }
    kittyDevelopment.ifPresent(alternatives::add);
    var comparedOffers = List.copyOf(alternatives);
    // 동등성 검사에서는 실전용 단축 예산 대신 호출자의 제한 안에서 같은 표본을 완주한다.
    if (!Boolean.getBoolean("mighty.verification.fixedAuctionSample")) {
      deadline = Math.min(deadline,
          start + (uncontested ? FIRST_OPENING_MAX_NANOS : FIRST_CONTEST_MAX_NANOS));
    }
    shorten.accept(deadline);
    AuctionDiagnostics.count(AuctionDiagnostics.Counter.BASE_CANDIDATES,
        comparedOffers.size() + (passAllowed ? 1 : 0));
    var completed = new ArrayList<CompletedDeal>();
    var base = evaluateEarly(view, standing, comparedOffers, fallback, deadline, order, pool, random,
        completed, true, kittyDevelopment, false, false);
    if (completed.size() < CONTEST_SCREEN_PER_PROFILE || deadline - System.nanoTime() <= 0) {
      return base.choice();
    }
    var safeOffers = comparedOffers.stream().filter(offer -> !kittyDevelopment.equals(Optional.of(offer))
        || completed.stream().map(deal -> deal.outcomes().get(offer))
            .filter(java.util.Objects::nonNull)
            .noneMatch(outcome -> outcome.lostMain()
                && outcome.result().teamPoints() <= outcome.result().contract().points() - 10))
        .toList();
    if (safeOffers.isEmpty()) return base.choice();
    return compareRebids(view, safeOffers, base, completed, order, fallback, deadline, start,
        shorten, policy, allowDisguise, false).choice();
  }

  /**
   * Paired comparison of a new recovery route. Incomplete samples leave the
   * original policy in charge; they do not publish a speculative NT.
   */
  static Optional<BiddingAction> evaluateRecoveryContest(BiddingView view, PublicBid standing,
      List<BidOffer> alternatives, AtomicReference<BiddingAction> fallback, long deadline) {
    long stop = Math.min(deadline, System.nanoTime() + FIRST_CONTEST_MAX_NANOS);
    var seats = view.bidding().participants().seats();
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, seats), Set.copyOf(seats));
    var pool = new ArrayList<>(DeckFactory.create().stream()
        .filter(c -> !view.hand().contains(c)).toList());
    var random = new Random(view.hand().stream().map(Card::toCode).sorted().toList().hashCode());
    var observed = modeledHistory(view, standing);
    var rivalBid = ((BidOffer) standing.action()).bid();
    var totals = estimates(alternatives);
    var service = trialService();
    AuctionDiagnostics.count(AuctionDiagnostics.Counter.BASE_CANDIDATES, totals.size());
    BiddingAction best = BidPass.INSTANCE;
    int completed = 0;
    for (int attempt = 0; attempt < CONTEST_DRAW_LIMIT && completed < NAMED_COUNTER_MAX_PAIRS
        && System.nanoTime() < stop; attempt++) {
      if (Thread.currentThread().isInterrupted()) throw new CancellationException();
      AuctionDiagnostics.count(AuctionDiagnostics.Counter.DRAWS, 1);
      Collections.shuffle(pool, random);
      var sampledRival = BiddingHand.from(pool.subList(0, 10));
      double likelihood = recoveryRivalLikelihood(sampledRival, rivalBid, observed);
      if (random.nextDouble() >= likelihood) continue;
      var hands = dealHands(seats, view.self(), view.hand(), standing.seat(), pool);
      var kitty = List.copyOf(pool.subList(40, 43));
      AuctionDiagnostics.count(AuctionDiagnostics.Counter.ACCEPTED, 1);
      var batch = new LinkedHashMap<BiddingAction, AuctionOutcome>();
      for (var action : totals.keySet()) {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException();
        if (System.nanoTime() >= stop) break;
        var responses = AuctionContinuation.lightPolicy(view.self());
        var next = AuctionContinuation.finish(view, action, hands, responses);
        batch.put(action, playQuickAward(view, next, order, hands, kitty, service));
      }
      if (batch.size() != totals.size()) break;
      batch.forEach((action, outcome) -> totals.get(action).add(outcome,
          onDeclarerTeam(outcome.result(), view.self()) == onDeclarerTeam(outcome.result(), standing.seat())));
      AuctionDiagnostics.count(AuctionDiagnostics.Counter.BASE_PAIRS, 1);
      completed++;
      if (completed >= NAMED_COUNTER_MIN_PAIRS) {
        best = confirmedRecoveryReentry(totals);
        publish(fallback, best, AuctionDiagnostics.Choice.BASELINE, totals);
      }
    }
    var trace = java.util.logging.Logger.getLogger("mighty.ai.bidding");
    trace.fine("RECOVERY_REENTRY standing=" + rivalBid + " matchedPairs=" + completed + " choice=" + best);
    if (trace.isLoggable(java.util.logging.Level.FINE) && completed > 0) {
      final int pairs = completed;
      var pass = totals.get(BidPass.INSTANCE);
      totals.forEach((action, estimate) -> trace.fine("RECOVERY_REENTRY_REVIEW action=" + action
          + " mean=" + estimate.total() / pairs + " lowerVsPass="
          + PairedSettlementComparison.lowerGainBound(pass.sampleSettlements, estimate.sampleSettlements)
          + " severe=" + estimate.risk.hasCollapsedBackRun()
          + " allyBoards=" + estimate.bidderIsAlly().deals
          + " opposingBoards=" + estimate.bidderIsOpponent().deals));
    }
    return completed < NAMED_COUNTER_MIN_PAIRS ? Optional.empty() : Optional.of(best);
  }

  private static double recoveryRivalLikelihood(BiddingHand hand, Bid latest, List<ObservedBid> observed) {
    var early = EarlyAuctionPlan.assess(hand);
    boolean includedLatest = false;
    double likelihood = 1.0;
    boolean contextual = observed.stream().anyMatch(e -> e.competitive() && e.offered().equals(latest));
    for (var entry : observed) {
      if (contextual && !entry.offered().equals(latest)) continue;
      boolean latestEntry = entry.offered().equals(latest);
      includedLatest |= latestEntry;
      double weight = contextual && latestEntry ? AuctionDealWeights.competitiveAcceptance(hand, latest, entry.pressured())
          : early.likelihood(entry.previous(), entry.offered());
      // Some natural jumps are not emitted by the early random model. Admit
      // real support for this suit/height, never an unconditioned rival hand.
      if (weight == 0 && latestEntry && genuinelySupportsReentryRival(hand, latest)) weight = 1;
      likelihood *= weight;
    }
    return includedLatest || genuinelySupportsReentryRival(hand, latest) ? likelihood : 0;
  }

  static boolean genuinelySupportsReentryRival(BiddingHand hand, Bid latest) {
    if (latest.trump() == Trump.NO_TRUMP || latest.points() < 16 || latest.points() > 17) return false;
    var suited = SuitBidEvaluator.assess(CandidateResources.from(hand, latest.trump()));
    return suited.canCompete() && suited.ceilingPoints() >= latest.points();
  }

  static BiddingAction confirmedRecoveryReentry(Map<BiddingAction, Estimate> totals) {
    var pass = totals.get(BidPass.INSTANCE);
    int pairs = pass.sampleSettlements.size();
    if (pairs < NAMED_COUNTER_MIN_PAIRS) return BidPass.INSTANCE;
    BiddingAction bestSuit = BidPass.INSTANCE;
    BiddingAction bestNt = BidPass.INSTANCE;
    for (var item : totals.entrySet()) {
      if (!(item.getKey() instanceof BidOffer offer)) continue;
      var estimate = item.getValue();
      if (estimate.sampleSettlements.size() != pairs || estimate.risk.hasCollapsedBackRun()
          || !estimate.confirmsRaiseOver(pass)) continue;
      if (offer.bid().trump() == Trump.NO_TRUMP) {
        if (estimate.total() > totals.get(bestNt).total()) bestNt = offer;
      } else if (estimate.total() > totals.get(bestSuit).total()) {
        bestSuit = offer;
      }
    }
    return bestNt != BidPass.INSTANCE && totals.get(bestNt).confirmsRaiseOver(totals.get(bestSuit))
        ? bestNt : bestSuit;
  }


  private static StandingComparison evaluateHigher(
      BiddingView view, PublicBid standing, List<BidOffer> alternatives,
      AtomicReference<BiddingAction> fallback, long deadline,
      PlayOrder order, ArrayList<Card> pool, Random random, List<CompletedDeal> completed) {
    var bid = ((BidOffer) standing.action()).bid();
    var seats = view.bidding().participants().seats();
    Map<BidProfile, List<List<Card>>> deals = new EnumMap<>(BidProfile.class);
    for (var profile : BidProfile.values()) {
      deals.put(profile, new ArrayList<>());
    }
    for (int attempt = 0; attempt < CONTEST_DRAW_LIMIT && deadline - System.nanoTime() > 0; attempt++) {
      if (Thread.currentThread().isInterrupted()) throw new CancellationException();
      AuctionDiagnostics.count(AuctionDiagnostics.Counter.DRAWS, 1);
      long drawStart = AuctionDiagnostics.start();
      Collections.shuffle(pool, random);
      var profile = bidProfile(BiddingHand.from(pool.subList(0, 10)), bid);
      AuctionDiagnostics.end(AuctionDiagnostics.Phase.DRAW, drawStart);
      var samples = deals.get(profile);
      if (samples != null && samples.size() < CONTEST_MAX_PER_PROFILE) {
        samples.add(List.copyOf(pool));
      }
      if (deals.values().stream().allMatch(draws -> draws.size() >= CONTEST_MAX_PER_PROFILE)) break;
    }
    if (bid.points() > 15) {
      var genuine = deals.get(BidProfile.GENUINE);
      // 희귀한 고공약을 균등 배분에서 못 찾으면 선언을 설명하는 패를 추가로 찾아봅니다.
      for (int attempt = 0;
          attempt < DRAW_LIMIT && genuine.size() < CONTEST_SCREEN_PER_PROFILE
              && deadline - System.nanoTime() > 0;
          attempt++) {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException();
        AuctionDiagnostics.count(AuctionDiagnostics.Counter.DRAWS, 1);
        long drawStart = AuctionDiagnostics.start();
        Collections.shuffle(pool, random);
        var targeted = prioritizeBidControls(pool, bid);
        if (bidProfile(BiddingHand.from(targeted.subList(0, 10)), bid) == BidProfile.GENUINE) {
          genuine.add(targeted);
        }
        AuctionDiagnostics.end(AuctionDiagnostics.Phase.DRAW, drawStart);
      }
    }
    int limit = deals.values().stream()
        .filter(draws -> !draws.isEmpty())
        .mapToInt(List::size)
        .min().orElse(0);
    Map<BidProfile, Map<BiddingAction, Estimate>> byProfile =
        new EnumMap<>(BidProfile.class);
    deals.forEach((profile, draws) -> {
      if (!draws.isEmpty()) byProfile.put(profile, estimates(alternatives));
    });
    var totals = estimates(alternatives);
    var service = RoundService.strategic();
    BiddingAction best = BidPass.INSTANCE;
    for (int i = 0; i < limit && deadline - System.nanoTime() > 0; i++) {
      Map<BidProfile, Map<BiddingAction, AuctionOutcome>> batch =
          new EnumMap<>(BidProfile.class);
      var paired = new ArrayList<CompletedDeal>();
      for (var profile : byProfile.keySet()) {
        var deck = deals.get(profile).get(i);
        var hands = dealHands(seats, view.self(), view.hand(), standing.seat(), deck);
        var outcomes = new LinkedHashMap<BiddingAction, AuctionOutcome>();
        var kitty = List.copyOf(deck.subList(40, 43));
        AuctionDiagnostics.count(AuctionDiagnostics.Counter.ACCEPTED, 1);
        for (var action : totals.keySet()) {
          if (Thread.currentThread().isInterrupted()) throw new CancellationException();
          if (deadline - System.nanoTime() <= 0) return new StandingComparison(best, byProfile);
          outcomes.put(
              action, playQuickAward(view, AuctionContinuation.allPass(view, action), order, hands, kitty, service));
        }
        batch.put(profile, outcomes);
        paired.add(new CompletedDeal(hands, kitty, Map.copyOf(outcomes)));
      }
      // 일부 후보만 끝났을 때는 직전의 균형 표본을 그대로 사용합니다.
      for (var entry : batch.entrySet()) {
        for (var action : totals.keySet()) {
          var outcome = entry.getValue().get(action);
          var result = outcome.result();
          boolean allied =
              onDeclarerTeam(result, view.self()) == onDeclarerTeam(result, standing.seat());
          byProfile.get(entry.getKey()).get(action).add(result, outcome.settlement(), allied);
          totals.get(action).add(outcome, allied);
        }
      }
      best = bestChoice(totals);
      completed.addAll(paired);
      AuctionDiagnostics.count(AuctionDiagnostics.Counter.BASE_PAIRS, paired.size());
      publish(fallback, best, AuctionDiagnostics.Choice.BASELINE, totals);
      if (i + 1 >= CONTEST_SCREEN_PER_PROFILE && clearlyAhead(best, totals)) break;
    }
    return new StandingComparison(best, byProfile);
  }

  private record ObservedBid(Bid previous, Bid offered, boolean competitive, boolean pressured) {}

  private static List<ObservedBid> modeledHistory(BiddingView view, PublicBid standing) {
    var observed = new ArrayList<ObservedBid>();
    PublicBid standingBefore = null;
    for (var entry : view.bidding().history()) {
      if (entry.action() instanceof BidOffer offer) {
        if (entry.seat().equals(standing.seat())
            && offer.bid().points() >= 15 && offer.bid().points() <= 16) {
          Bid previous = standingBefore == null ? null : ((BidOffer) standingBefore.action()).bid();
          observed.add(new ObservedBid(previous, offer.bid(), AuctionDealWeights.contextualEnabled()
              && AuctionDealWeights.suitedChallenge(standingBefore, entry), AuctionDealWeights.contextualEnabled()
              && AuctionDealWeights.sameSuitChallenge(standingBefore, entry)));
        }
        standingBefore = entry;
      }
    }
    return observed;
  }

  // The opening screen must not start nested play simulations. Use the
  // same policy for replayed and reused outcomes in the rebid comparison.
  private static boolean openingScreen(BiddingView view, boolean firstDeclaration) {
    return firstDeclaration && view.bidding().highestBid()
        .map(b -> ((BidOffer) b.action()).bid().points() < 15).orElse(true);
  }

  private static RoundService auctionService(BiddingView view, boolean firstDeclaration) {
    return openingScreen(view, firstDeclaration) ? trialService() : RoundService.strategic();
  }

  private static RoundService trialService() {
    return new RoundService(new mighty.ai.preparation.RuleDiscardPolicy(),
        new mighty.ai.preparation.RuleFriendPolicy(),
        new mighty.ai.play.RulePlayPolicy()::chooseForContractTrial);
  }

  // A first 16 over 15NT can also be an attempt to take the kitty with a long suit.
  // Admit those hands to the draw pool without assigning the player a fixed bluff rate.
  // Stress-test our opening only. Never return this rival's speculative bid as our live action.
  static Function<BiddingView, BiddingAction> pressureResponse(
      Seat opener, Function<BiddingView, BiddingAction> ordinary) {
    return view -> {
      var normal = ordinary.apply(view);
      var standing = view.bidding().highestBid().orElseThrow();
      if (normal != BidPass.INSTANCE || view.self().equals(opener) || !standing.seat().equals(opener)
          || !(standing.action() instanceof BidOffer top)
          || !top.bid().equals(new Bid(15, Trump.NO_TRUMP))) return normal;
      var hand = BiddingHand.from(view.hand());
      for (var action : LegalBiddingActions.bidAndPassActions(view.bidding())) {
        if (action instanceof BidOffer offer && plausiblePressure(hand, top.bid(), offer.bid()))
          return offer;
      }
      return normal;
    };
  }

  static boolean plausiblePressure(BiddingHand hand, Bid previous, Bid offered) {
    return plausiblePressure(hand, previous, offered, true);
  }

  private static boolean plausiblePressure(BiddingHand hand, Bid previous, Bid offered, boolean expanded) {
    if (previous == null || previous.points() != 15 || previous.trump() != Trump.NO_TRUMP
        || offered.points() != 16 || offered.trump() == Trump.NO_TRUMP) return false;
    var suit = CandidateResources.from(hand, offered.trump());
    if (!expanded && (suit.length() < 5 || suit.has(Rank.ACE))) return false;
    boolean supportedFour = suit.length() == 4 && suit.hasSideOpening()
        && (suit.has(Rank.ACE) || suit.has(Rank.KING) && suit.has(Rank.QUEEN));
    if (!supportedFour && !(suit.length() >= 5 && (suit.has(Rank.ACE)
        || suit.has(Rank.KING) || suit.has(Rank.QUEEN) || suit.has(Rank.JACK)))) return false;
    var policy = new FirstBidPolicy(hand);
    for (var trump : Trump.values()) {
      if ((trump != Trump.NO_TRUMP && hand.trumpCount(trump) > suit.length())
          || policy.genuine(new Bid(16, trump))) return false;
    }
    return true;
  }

  private static StandingComparison evaluateEarly(
      BiddingView view, PublicBid standing, List<BidOffer> alternatives,
      AtomicReference<BiddingAction> fallback, long deadline,
      PlayOrder order, ArrayList<Card> pool, Random random, List<CompletedDeal> paired,
      boolean firstDeclaration, Optional<BidOffer> kittyDevelopment, boolean defense, boolean namedKingCounter) {
    var observed = standing == null ? List.<ObservedBid>of() : modeledHistory(view, standing);
    var totals = estimates(alternatives);
    if (standing == null) totals.remove(BidPass.INSTANCE);
    Map<BidProfile, Map<BiddingAction, Estimate>> byProfile = new EnumMap<>(BidProfile.class);
    var service = defense ? trialService() : auctionService(view, firstDeclaration);
    var settlements = new LinkedHashMap<BiddingAction, AuctionOutcome>();
    BiddingAction best = fallback.get();
    int completed = 0;
    var bid = standing == null ? null : ((BidOffer) standing.action()).bid();
    var seats = view.bidding().participants().seats();
    var rival = standing == null
        ? seats.stream().filter(seat -> !seat.equals(view.self())).findFirst().orElseThrow()
        : standing.seat();
    boolean compatibility = false;
    var own = BiddingHand.from(view.hand());
    var sixteenResponse = firstDeclaration && isSuitedFifteen(bid)
        ? new FirstBidPolicy(own) : null;
    boolean jokerDefense = defense && own.hasJoker();
    boolean guard = standing != null && RuleBiddingPolicy.defendingFifteenNoTrump(view, standing);
    boolean modelPressure = jokerDefense || defense && observed.size() == 1
        && view.bidding().history().stream()
            .filter(e -> e.seat().equals(rival) && e.action() instanceof BidOffer).count() == 1;
    boolean allowInitialSixteen = namedKingCounter && standing != null && !rival.equals(view.self())
        && observed.size() == 1 && observed.get(0).previous() == null
        && bid.equals(observed.get(0).offered()) && bid.points() == 16 && bid.trump() != Trump.NO_TRUMP
        && view.bidding().history().stream()
            .filter(e -> e.seat().equals(rival) && e.action() instanceof BidOffer).count() == 1;
    boolean rebidPaths = defense && guard && NoTrumpRebidPaths.enabled();
    var revised = defense && standing != null
        ? NoTrumpRebidRevised.atDecision(view, standing) : Optional.<NoTrumpRebidRevised.Assessment>empty();
    var responses = jokerDefense || rebidPaths || revised.isPresent()
        ? AuctionContinuation.lightPolicy(view.self()) : null;
    var ntAction = new BidOffer(NoTrumpRebidRevised.SIXTEEN);
    var conversion = revised.filter(NoTrumpRebidRevised.Assessment::conversion)
        .filter(plan -> totals.containsKey(ntAction))
        .map(NoTrumpRebidRevised::conversion);
    var converted = new Estimate();
    boolean previousSelectionUsedConversion = false;
    if (conversion.isPresent()) AuctionDiagnostics.count(AuctionDiagnostics.Counter.EXTRA_CANDIDATES, 1);
    int targetPairs = namedKingCounter ? NAMED_COUNTER_MAX_PAIRS : CONTEST_MAX_PER_PROFILE;
    // The dedicated pressure/defense sampler already models this public response.
    // Do not replace its supported draws with a second, uncalibrated prior.
    // Keep contextual coverage for ordinary competition lacking that model.
    boolean contextual = !modelPressure
        && observed.stream().anyMatch(e -> e.competitive() && e.offered().equals(bid));
    for (int attempt = 0; attempt < CONTEST_DRAW_LIMIT && completed < targetPairs
        && deadline - System.nanoTime() > 0; attempt++) {
      if (Thread.currentThread().isInterrupted()) throw new CancellationException();
      AuctionDiagnostics.count(AuctionDiagnostics.Counter.DRAWS, 1);
      long drawStart = AuctionDiagnostics.start();
      Collections.shuffle(pool, random);
      var sampledRival = bid == null || bid.points() < 15 ? null : BiddingHand.from(pool.subList(0, 10));
      var plan = sampledRival == null ? null : EarlyAuctionPlan.assess(sampledRival);
      if (firstDeclaration && attempt == DRAW_LIMIT && paired.isEmpty()) compatibility = true;
      double likelihood = 1.0;
      for (var entry : observed) {
        if (contextual && !entry.offered().equals(bid)) continue;
        double weight = contextual && entry.offered().equals(bid)
            ? AuctionDealWeights.competitiveAcceptance(sampledRival, bid, entry.pressured())
            : plan.likelihood(entry.previous(), entry.offered());
        if (modelPressure && weight == 0
            && plausiblePressure(BiddingHand.from(pool.subList(0, 10)), entry.previous(),
                entry.offered(), jokerDefense)) {
          weight = 1.0;
        }
        // The early opener model does not emit an initial suited 16. Admit
        // only simulated hands that genuinely support that denomination/height.
        if (allowInitialSixteen && weight == 0.0
            && supportsInitialSuitedSixteen(BiddingHand.from(pool.subList(0, 10)), bid)) {
          weight = 1.0;
        }
        if (compatibility && weight == 0.0
            && new FirstBidPolicy(BiddingHand.from(pool.subList(0, 10))).genuine(entry.offered())) {
          // 옛 관측 모형이 표본을 전혀 받지 못했을 때만 선언을 직접 감당하는 배분으로 대체합니다.
          weight = 1.0;
        }
        likelihood *= weight;
      }
      AuctionDiagnostics.end(AuctionDiagnostics.Phase.DRAW, drawStart);
      // 입찰 확률로 채택한 배분만 끝까지 플레이하므로 정산에 같은 확률을 다시 곱하지 않습니다.
      // Revised high contests must also fit the actual higher public offer, not
      // only the earlier 16. The default opponent model is a hypothesis, not a hand read.
      if (revised.isPresent() && bid.points() > 16 && !plausibleBid(sampledRival, bid.trump(), bid.points())) {
        likelihood = 0.0;
      }
      if (random.nextDouble() >= likelihood) {
        continue;
      }
      var hands = dealHands(seats, view.self(), view.hand(), rival, pool);
      AuctionDiagnostics.count(AuctionDiagnostics.Counter.ACCEPTED, 1);
      var kitty = List.copyOf(pool.subList(40, 43));
      settlements.clear();
      for (var action : totals.keySet()) {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException();
        if (deadline - System.nanoTime() <= 0) return new StandingComparison(best, byProfile);
        var auction = responses != null ? AuctionContinuation.finish(view, action, hands, responses)
            : AuctionContinuation.allPass(view, action);
        boolean fixedStay = conversion.isPresent() && action.equals(ntAction)
            && auction.award().declarer().equals(view.self())
            && auction.award().contract().equals(NoTrumpRebidRevised.SIXTEEN);
        settlements.put(action, fixedStay
            ? playQuickAward(view, auction, order, hands, kitty, service, false, NoTrumpRebidRevised.SIXTEEN)
            : playQuickAward(view, auction, order, hands, kitty, service));
      }
      var profile = plan != null && plan.disguise().filter(bid.trump()::equals).isPresent()
          ? BidProfile.HIDDEN_SUIT : BidProfile.GENUINE;
      var estimates = byProfile.computeIfAbsent(profile, key -> estimates(alternatives));
      settlements.forEach((action, outcome) -> {
        var result = outcome.result();
        boolean allied =
            onDeclarerTeam(result, view.self()) == onDeclarerTeam(result, rival);
        totals.get(action).add(outcome, allied);
        estimates.get(action).add(result, outcome.settlement(), allied);
      });
      paired.add(new CompletedDeal(hands, kitty, Map.copyOf(settlements)));
      AuctionDiagnostics.count(AuctionDiagnostics.Counter.BASE_PAIRS, 1);
      completed++;
      BiddingAction prefix;
      if (sixteenResponse != null) {
        prefix = confirmedSuitedFifteenResponse(totals, kittyDevelopment, completed, sixteenResponse, best);
      } else {
        prefix = firstDeclaration ? bestScreenedChoice(totals, kittyDevelopment, completed) : bestChoice(totals);
      }
      if (defense) prefix = confirmedDefense(totals, own, namedKingCounter);
      if (guard && totals.get(prefix).risk.hasCollapsedBackRun()) prefix = BidPass.INSTANCE;
      // The completed primary prefix is already valid without the optional before-kitty route.
      // A timeout during that route must not suppress it. A prior fully checked choice
      // attributable to conversion remains valid until the next complete expanded prefix.
      if (!previousSelectionUsedConversion) {
        best = prefix;
        publish(fallback, best, AuctionDiagnostics.Choice.BASELINE, totals);
      }

      Map<BiddingAction, Estimate> published = totals;
      if (conversion.isPresent()) {
        var stayOutcome = settlements.get(ntAction);
        AuctionOutcome revisedConversion;
        if (stayOutcome.auction().award().declarer().equals(view.self())
            && stayOutcome.auction().award().contract().equals(NoTrumpRebidRevised.SIXTEEN)) {
          if (deadline - System.nanoTime() <= 0) return new StandingComparison(best, byProfile);
          revisedConversion = playQuickAward(view, stayOutcome.auction(), order, hands, kitty, service,
              false, conversion.orElseThrow());
        } else {
          revisedConversion = stayOutcome; // Identical auction/outcome when no 16NT-before-kitty decision exists.
          AuctionDiagnostics.count(AuctionDiagnostics.Counter.REUSED, 1);
        }
        var r = revisedConversion.result();
        converted.add(revisedConversion, onDeclarerTeam(r, view.self()) == onDeclarerTeam(r, rival));
        AuctionDiagnostics.count(AuctionDiagnostics.Counter.EXTRA_PAIRS, 1);
        var stay = totals.get(ntAction);
        if (!converted.risk.hasCollapsedBackRun() && converted.confirmsRaiseOver(stay)) {
          published = new LinkedHashMap<>(totals);
          published.put(ntAction, converted);
        }
        var diag = AuctionDiagnostics.active();
        if (diag != null) diag.additional = "B08-R " + revised.orElseThrow()
            + "; stay=" + stay.total() + "/" + stay.sampleSettlements.size()
            + "; convert " + conversion.orElseThrow() + "=" + converted.total()
            + "/" + converted.sampleSettlements.size()
            + "; conversionRisk=" + converted.risk.hasCollapsedBackRun();
        best = confirmedDefense(published, own, namedKingCounter);
        if (guard && published.get(best).risk.hasCollapsedBackRun()) best = BidPass.INSTANCE;
        previousSelectionUsedConversion = !best.equals(prefix);
        publish(fallback, best, AuctionDiagnostics.Choice.BASELINE, published);
      } else if (revised.isPresent() && AuctionDiagnostics.active() != null) {
        AuctionDiagnostics.active().additional = "B08-R " + revised.orElseThrow();
      }
      if (!jokerDefense && completed >= CONTEST_SCREEN_PER_PROFILE && clearlyAhead(best, published)) break;
    }
    return new StandingComparison(best, byProfile);
  }

  private static boolean isSuitedFifteen(Bid bid) {
    return bid != null && bid.points() == 15 && bid.trump() != Trump.NO_TRUMP;
  }

  static BiddingAction confirmedSuitedFifteenResponse(
      Map<BiddingAction, Estimate> totals, Optional<BidOffer> kittyDevelopment, int completed,
      FirstBidPolicy policy, BiddingAction established) {
    var pass = totals.get(BidPass.INSTANCE);
    if (completed < CONTEST_SCREEN_PER_PROFILE || pass.sampleSettlements.size() != completed) {
      return established;
    }
    var ordinary = new LinkedHashMap<>(totals);
    var supplemental = new LinkedHashMap<BiddingAction, Estimate>();
    totals.forEach((action, estimate) -> {
      if (action instanceof BidOffer offer && offer.bid().points() == 16
          && offer.bid().trump() != Trump.NO_TRUMP && !policy.genuine(offer.bid())) {
        ordinary.remove(action);
        supplemental.put(action, estimate);
      }
    });
    var verified = bestScreenedChoice(ordinary, kittyDevelopment, completed);
    var baseline = ordinary.get(verified);
    for (var entry : supplemental.entrySet()) {
      var score = entry.getValue();
      if (score.sampleSettlements.size() == completed && !score.risk.hasCollapsedBackRun()
          && score.total() > totals.get(verified).total()
          && score.confirmsRaiseOver(pass) && score.confirmsRaiseOver(baseline)) {
        verified = entry.getKey();
      }
    }
    return verified;
  }

  static boolean supportsInitialSuitedSixteen(BiddingHand rival, Bid bid) {
    if (bid.points() != 16 || bid.trump() == Trump.NO_TRUMP) return false;
    var suited = SuitBidEvaluator.assess(CandidateResources.from(rival, bid.trump()));
    return suited.canCompete() && suited.ceilingPoints() >= bid.points();
  }

  static BiddingAction confirmedDefense(Map<BiddingAction, Estimate> totals, BiddingHand hand) {
    return confirmedDefense(totals, hand, false);
  }

  private static BiddingAction confirmedDefense(
      Map<BiddingAction, Estimate> totals, BiddingHand hand, boolean strictPaired) {
    var pass = totals.get(BidPass.INSTANCE);
    int count = pass.sampleSettlements.size();
    if (count < (strictPaired ? NAMED_COUNTER_MIN_PAIRS : CONTEST_SCREEN_PER_PROFILE))
      return BidPass.INSTANCE;
    BiddingAction best = BidPass.INSTANCE;

    for (var entry : totals.entrySet()) {
      if (!(entry.getKey() instanceof BidOffer offer)) continue;
      var estimate = entry.getValue();
      if (estimate.sampleSettlements.size() != count || estimate.risk.hasCollapsedBackRun()
          || estimate.total() <= totals.get(best).total()) continue;
      // Only relax the paired test on a full sample with no observed main-suit collapse.
      if (strictPaired || count < CONTEST_MAX_PER_PROFILE || !hand.hasJoker() || estimate.risk.hasCollapse()) {
        if (!estimate.confirmsRaiseOver(pass)) continue;
      } else if (!hand.hasMighty(offer.bid().trump())) {
        double largest = 0;
        for (int i = 0; i < count; i++) {
          largest = Math.max(largest, estimate.sampleSettlements.get(i).doubleValue()
              - pass.sampleSettlements.get(i).doubleValue());
        }
        if (estimate.total() - pass.total() <= largest) continue;
      }
      best = entry.getKey();
    }
    // An established spread NT can have uneven positive settlements because
    // different suits develop on different deals. Do not let one non-backrun
    // collapse force a weaker suited bid when the advantage survives without
    // its single best deal. A short sample or a collapsed backrun never qualifies.
    if (!strictPaired && count == CONTEST_MAX_PER_PROFILE
        && mighty.ai.planning.SpreadNoTrumpPlan.available(hand)) {
      var baseline = totals.get(best);
      for (var entry : totals.entrySet()) {
        if (!(entry.getKey() instanceof BidOffer offer)
            || offer.bid().trump() != Trump.NO_TRUMP
            || offer.bid().points() != 16) continue;
        var nt = entry.getValue();
        if (!nt.risk.hasCollapsedBackRun()
            && gainSurvivesWithoutBestPair(nt.sampleSettlements, baseline.sampleSettlements)
            && gainSurvivesWithoutBestPair(nt.sampleSettlements, pass.sampleSettlements)) {
          return offer;
        }
      }
    }

    return best;
  }

  static BiddingAction splitFifteenOpening(
      BiddingView view, BidOffer fourteen, AtomicReference<BiddingAction> fallback,
      long deadline, LongConsumer shorten) {
    var fifteen = new BidOffer(new Bid(15, fourteen.bid().trump()));
    long stop = Math.min(deadline, System.nanoTime() + FIRST_OPENING_MAX_NANOS);
    shorten.accept(stop);
    var seats = view.bidding().participants().seats();
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, seats), Set.copyOf(seats));
    var rival = seats.stream().filter(s -> !s.equals(view.self())).findFirst().orElseThrow();
    var pool = new ArrayList<>(DeckFactory.create().stream()
        .filter(c -> !view.hand().contains(c)).toList());
    var random = new Random(view.hand().stream().map(Card::toCode).sorted().toList().hashCode());
    AuctionDiagnostics.offered(List.of(fourteen, fifteen));
    AuctionDiagnostics.count(AuctionDiagnostics.Counter.BASE_CANDIDATES, 2);
    try (var roundOnly = ChipEvaluation.roundOnly()) {
      return compareSplitFifteen(view, fourteen, fifteen, fallback, order, seats, rival, pool,
          random, trialService(), stop);
    }
  }

  static boolean ownFifteenQualified(List<? extends Number> own) {
    return gainSurvivesWithoutBestPair(own, Collections.nCopies(own.size(), 0));
  }

  private static BiddingAction compareSplitFifteen(
      BiddingView view, BidOffer fourteen, BidOffer fifteen, AtomicReference<BiddingAction> fallback,
      PlayOrder order, List<Seat> seats, Seat rival, List<Card> pool, Random random,
      RoundService service, long stop) {
    fallback.set(fourteen);
    var held = new ArrayList<CompletedDeal>();
    var own = new ArrayList<Number>();
    var trace = AuctionDiagnostics.active();
    if (trace != null) trace.splitEntry = "OWN_INCOMPLETE";
    // Cost cap inherited from compareEntry: complete the two phases on the same draws.
    int target = 2 * CONTEST_MAX_PER_PROFILE;
    for (int i = 0; i < target; i++) {
      if (System.nanoTime() >= stop) return fourteen;
      if (Thread.currentThread().isInterrupted()) throw new CancellationException();
      Collections.shuffle(pool, random);
      var hands = dealHands(seats, view.self(), view.hand(), rival, pool);
      var kitty = List.copyOf(pool.subList(40, 43));
      var award = AuctionContinuation.allPass(view, fifteen);
      // Qualify this contract without any benefit from an overcall or contract change.
      var forced = playQuickAward(view, award, order, hands, kitty, service, true);
      own.add(forced.settlement());
      held.add(new CompletedDeal(hands, kitty, Map.of()));
      if (trace != null) trace.splitOwn = own.size() + "/" + scoreSum(own);
    }
    if (!ownFifteenQualified(own)) {
      if (trace != null) trace.splitEntry = "OWN_REJECTED";
      return fourteen;
    }
    if (trace != null) trace.splitEntry = "AUCTION_INCOMPLETE";
    var a = new Estimate();
    var b = new Estimate();
    for (var deal : held) {
      if (System.nanoTime() >= stop) return fourteen;
      var aw14 = AuctionContinuation.finishSplitEntry(view, fourteen, deal.hands());
      var r14 = playQuickAward(view, aw14, order, deal.hands(), deal.kitty(), service);
      if (System.nanoTime() >= stop) return fourteen;
      var aw15 = AuctionContinuation.finishSplitEntry(view, fifteen, deal.hands());
      var r15 = playQuickAward(view, aw15, order, deal.hands(), deal.kitty(), service);
      a.add(r14, onDeclarerTeam(r14.result(), view.self()) == onDeclarerTeam(r14.result(), rival));
      b.add(r15, onDeclarerTeam(r15.result(), view.self()) == onDeclarerTeam(r15.result(), rival));
      AuctionDiagnostics.count(AuctionDiagnostics.Counter.BASE_PAIRS, 1);
    }
    if (trace != null) trace.splitAuction = target + "/" + a.total() + "/" + b.total();
    boolean better = gainSurvivesWithoutBestPair(b.sampleSettlements, a.sampleSettlements)
        && checkMainSuit(fifteen, Map.of(fourteen, a, fifteen, b)).equals(fifteen);
    if (trace != null) trace.splitEntry = better ? "FIFTEEN" : "AUCTION_REJECTED";
    return better ? fifteen : fourteen;
  }

  private static double scoreSum(List<? extends Number> scores) {
    return scores.stream().mapToDouble(Number::doubleValue).sum();
  }

  static boolean gainSurvivesWithoutBestPair(List<? extends Number> candidate,
      List<? extends Number> alternative) {
    if (candidate.size() < 2 || candidate.size() != alternative.size()) return false;
    double sum = 0;
    double best = 0;
    for (int i = 0; i < candidate.size(); i++) {
      double gain = candidate.get(i).doubleValue() - alternative.get(i).doubleValue();
      sum += gain;
      best = Math.max(best, gain);
    }
    return sum > best;
  }

  static BiddingAction bestScreenedChoice(
      Map<BiddingAction, Estimate> totals, Optional<BidOffer> kittyDevelopment, int completed) {
    if (kittyDevelopment.isEmpty()) return bestFirstChoice(totals);
    var development = kittyDevelopment.orElseThrow();
    var estimate = totals.get(development);
    // A kitty-only route must not buy upside at the cost of an observed collapse and backrun.
    if (completed >= CONTEST_SCREEN_PER_PROFILE
        && (estimate == null || !estimate.risk.hasCollapsedBackRun()))
      return bestFirstChoice(totals);
    var existing = new LinkedHashMap<>(totals);
    existing.remove(development);
    return bestFirstChoice(existing);
  }

  private static StandingComparison compareRebids(
      BiddingView view, List<BidOffer> alternatives, StandingComparison base,
      List<CompletedDeal> completed, PlayOrder order, AtomicReference<BiddingAction> fallback,
      long deadline, long start, LongConsumer shorten, FirstBidPolicy first, boolean allowDisguise,
      boolean defense) {
    var totals = estimates(alternatives);
    if (view.bidding().history().isEmpty()) totals.remove(BidPass.INSTANCE);
    var disguises = new LinkedHashMap<BidOffer, List<DisguiseTrial>>();
    if (first != null && base.choice() instanceof BidOffer offer
        && offer.bid().trump() != Trump.NO_TRUMP && first.genuine(offer.bid())) {
      var legal = LegalBiddingActions.bidAndPassActions(view.bidding()).stream()
          .filter(BidOffer.class::isInstance).map(BidOffer.class::cast).toList();
      first.disguises(offer.bid().points(), legal)
          .forEach(candidate -> disguises.put(candidate, new ArrayList<>()));
    }
    var diagnostic = AuctionDiagnostics.active();
    if (diagnostic != null && disguises.isEmpty()) {
      diagnostic.disguise = "ineligible: no genuine suited entry with a no-trump exit";
    }
    long now = System.nanoTime();
    // 기존 판단을 확보한 뒤, 거짓도 검증할 때만 추가 비교 시간을 더 배분합니다.
    // A faster opening screen should leave time to confirm at least three pairs.
    long extension = Math.min(EXTRA_MAX_NANOS, (now - start) / 4);
    if (!disguises.isEmpty()) extension *= 2;
    long stop = openingScreen(view, first != null)
        || Boolean.getBoolean("mighty.verification.fixedAuctionSample")
        ? deadline : Math.min(deadline, now + extension);
    shorten.accept(stop);
    var service = defense ? trialService() : auctionService(view, first != null);
    boolean guard = view.bidding().highestBid()
        .filter(b -> RuleBiddingPolicy.defendingFifteenNoTrump(view, b)).isPresent();
    AuctionDiagnostics.count(AuctionDiagnostics.Counter.EXTRA_CANDIDATES,
        totals.size() + disguises.size());
    // An early prefix may promote a challenger. At a high standing bid,
    // each later prefix must still justify replacing the original baseline.
    boolean suitedFifteenResponse = first != null && view.bidding().highestBid()
        .map(b -> isSuitedFifteen(((BidOffer) b.action()).bid())).orElse(false);
    boolean anchoredRebid = first == null && !defense && view.bidding().highestBid()
        .map(b -> ((BidOffer) b.action()).bid().points() >= 17).orElse(false);

    int pairs = 0;
    BiddingAction best = base.choice();
    var contested = new ArrayList<Map<BiddingAction, AuctionOutcome>>();
    for (var deal : completed) {
      var batch = new LinkedHashMap<BiddingAction, AuctionOutcome>();
      var reaction = AuctionContinuation.lightPolicy(view.self());
      for (var action : totals.keySet()) {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException();
        if (System.nanoTime() >= stop) {
          var trace = AuctionDiagnostics.active();
          if (trace != null) {
            trace.stop = AuctionDiagnostics.Stop.EXTRA_LIMIT;
          }
          return new StandingComparison(best, base.byProfile());
        }
        var response = first != null && action instanceof BidOffer offer
            && offer.bid().equals(new Bid(15, Trump.NO_TRUMP))
            ? pressureResponse(view.self(), reaction) : reaction;
        var auction = AuctionContinuation.finish(view, action, deal.hands(), response);
        var prior = deal.outcomes().get(action);
        if (prior != null && prior.auction().bidding().history().equals(auction.bidding().history())) {
          batch.put(action, prior);
          AuctionDiagnostics.count(AuctionDiagnostics.Counter.REUSED, 1);
        } else {
          batch.put(action, playQuickAward(view, auction, order, deal.hands(), deal.kitty(), service));
        }
      }
      batch.forEach((action, outcome) ->
          totals.get(action).add(outcome, false));
      contested.add(batch);
      AuctionDiagnostics.count(AuctionDiagnostics.Counter.EXTRA_PAIRS, 1);
      var trace = AuctionDiagnostics.active();
      if (trace != null) trace.additional = describe(totals);
      if (guard && totals.get(best).risk.hasCollapsedBackRun()) {
        best = BidPass.INSTANCE;
        publish(fallback, best, AuctionDiagnostics.Choice.ADDITIONAL, totals);
      }
      if (++pairs >= CONTEST_SCREEN_PER_PROFILE) {
        if (defense) {
          best = confirmedDefense(totals, BiddingHand.from(view.hand()));
          publish(fallback, best, AuctionDiagnostics.Choice.ADDITIONAL, totals);
          continue;
        }
        var challenger = suitedFifteenResponse
            ? confirmedSuitedFifteenResponse(totals, Optional.empty(), pairs, first, best)
            : first == null ? bestChoice(totals) : bestFirstChoice(totals);
        if (anchoredRebid) {
          var confirmed = confirmedStandingRebid(base.choice(), challenger, totals);
          if (!confirmed.equals(best)) {
            best = confirmed;
            publish(fallback, best, AuctionDiagnostics.Choice.ADDITIONAL, totals);
          }
          continue;
        }
        if (!challenger.equals(best)
            && !(guard && totals.get(challenger).risk.hasCollapsedBackRun())
            && totals.get(challenger).confirmsRaiseOver(totals.get(best))) {
          best = challenger;
          publish(fallback, best, AuctionDiagnostics.Choice.ADDITIONAL, totals);
        }
        if (!disguises.isEmpty()) break;
      }
    }
    if (first != null && best instanceof BidOffer genuine && first.genuine(genuine.bid())) {
      var mixed = evaluateDisguises(view, genuine, completed, contested, disguises,
          order, service, stop);
      if (allowDisguise && mixed.isPresent()
          && FirstBidPolicy.mix(genuine.bid().points(), RuleBiddingPolicy.openingRoll(view))) {
        best = mixed.orElseThrow();
        publish(fallback, best, AuctionDiagnostics.Choice.ADDITIONAL, totals);
      }
    }
    return new StandingComparison(best, base.byProfile());
  }

  static BiddingAction confirmedStandingRebid(BiddingAction baseline, BiddingAction challenger,
      Map<BiddingAction, Estimate> totals) {
    if (challenger.equals(baseline)) return baseline;
    return totals.get(challenger).confirmsRaiseOver(totals.get(baseline)) ? challenger : baseline;
  }

  private static Optional<BidOffer> evaluateDisguises(
      BiddingView view, BidOffer genuine, List<CompletedDeal> completed,
      List<Map<BiddingAction, AuctionOutcome>> contested,
      Map<BidOffer, List<DisguiseTrial>> disguises, PlayOrder order, RoundService service,
      long deadline) {
    if (disguises.isEmpty() || genuine.bid().trump() == Trump.NO_TRUMP) return Optional.empty();
    var truths = new ArrayList<DisguiseTrial>();
    for (int i = 0; i < CONTEST_SCREEN_PER_PROFILE; i++) {
      var deal = completed.get(i);
      truths.add(new DisguiseTrial(deal.outcomes().get(genuine), contested.get(i).get(genuine)));
      for (var entry : disguises.entrySet()) {
        var disguise = entry.getKey();
        if (disguise.bid().points() != genuine.bid().points()) return Optional.empty();
        if (Thread.currentThread().isInterrupted()) throw new CancellationException();
        if (System.nanoTime() >= deadline) return Optional.empty();
        var alone = AuctionContinuation.allPass(view, disguise);
        var auction =
            AuctionContinuation.finish(view, disguise, deal.hands(), AuctionContinuation.lightPolicy(view.self()));
        var first = playQuickAward(view, alone, order, deal.hands(), deal.kitty(), service);
        var second = alone.bidding().history().equals(auction.bidding().history())
            ? first : playQuickAward(view, auction, order, deal.hands(), deal.kitty(), service);
        entry.getValue().add(new DisguiseTrial(first, second));
      }
    }
    if (Thread.currentThread().isInterrupted() || System.nanoTime() >= deadline) {
      return Optional.empty();
    }
    var qualifies = disguises.entrySet().stream()
        .filter(entry -> qualifiesDisguise(view.self(), genuine, truths, entry.getValue()))
        .max(Comparator.comparingDouble(entry -> entry.getValue().stream()
            .mapToDouble(trial -> trial.contested().settlement()).sum()))
        .map(Map.Entry::getKey);
    var trace = AuctionDiagnostics.active();
    if (trace != null) trace.disguise = qualifies.map(Object::toString).orElse("ineligible: settled");
    return qualifies;
  }

  static boolean qualifiesDisguise(
      Seat self, BidOffer genuine, List<DisguiseTrial> truths, List<DisguiseTrial> disguised) {
    if (truths.size() != disguised.size()) return false;
    for (int i = 0; i < truths.size(); i++) {
      var truth = truths.get(i);
      var alternative = disguised.get(i);
      boolean maintainsContract = truth.uncontested().result().succeeded()
          && truth.uncontested().result().contract().equals(genuine.bid());
      if (maintainsContract && alternative.uncontested().settlement()
          < truth.uncontested().settlement() - FirstBidPolicy.MAX_DISGUISE_LOSS) return false;
      if (alternative.contested().auction().opponentRaised()
          && truth.contested().auction().award().declarer().equals(self)
          && (!alternative.contested().auction().award().declarer().equals(self)
              || !alternative.contested().result().succeeded())
          && alternative.contested().settlement()
              < truth.contested().settlement() - FirstBidPolicy.MAX_DISGUISE_LOSS) return false;
    }
    return FirstBidPolicy.smallLoss(
            truths.stream().map(trial -> trial.uncontested().settlement()).toList(),
            disguised.stream().map(trial -> trial.uncontested().settlement()).toList())
        && FirstBidPolicy.smallLoss(
            truths.stream().map(trial -> trial.contested().settlement()).toList(),
            disguised.stream().map(trial -> trial.contested().settlement()).toList());
  }

  private static void publish(
      AtomicReference<BiddingAction> fallback, BiddingAction choice,
      AuctionDiagnostics.Choice source, Map<BiddingAction, Estimate> totals) {
    fallback.set(choice);
    var trace = AuctionDiagnostics.active();
    if (trace != null) {
      trace.choice = source;
      if (source == AuctionDiagnostics.Choice.BASELINE) {
        trace.baseline = describe(totals);
      }
    }
  }

  private static String describe(Map<BiddingAction, Estimate> totals) {
    return totals.entrySet().stream()
        .map(entry -> entry.getKey() + "=" + entry.getValue().total() + "/"
            + entry.getValue().sampleSettlements.size())
        .toList().toString();
  }

  private static Map<BiddingAction, Estimate> estimates(List<BidOffer> alternatives) {
    var estimates = new LinkedHashMap<BiddingAction, Estimate>();
    estimates.put(BidPass.INSTANCE, new Estimate());
    alternatives.forEach(offer -> estimates.put(offer, new Estimate()));
    return estimates;
  }

  private static boolean clearlyAhead(BiddingAction best, Map<BiddingAction, Estimate> estimates) {
    var winner = estimates.get(best);
    return estimates.entrySet().stream()
        .filter(entry -> !entry.getKey().equals(best))
        .allMatch(entry -> winner.confirmsRaiseOver(entry.getValue()));
  }

  private static BidProfile bidProfile(BiddingHand hand, Bid advertised) {
    if (plausibleBid(hand, advertised.trump(), advertised.points())) return BidProfile.GENUINE;
    return java.util.Arrays.stream(Trump.values())
        .filter(other -> other != advertised.trump())
        .anyMatch(other -> plausibleBid(hand, other, advertised.points()))
        ? BidProfile.HIDDEN_SUIT
        : BidProfile.WEAK;
  }

  private static boolean plausibleBid(BiddingHand hand, Trump trump, int points) {
    if (trump == Trump.NO_TRUMP) {
      if (points == 15) {
        return FlexibleNoTrumpOpening.ordinaryWins(hand) >= 4
            && (hand.hasMighty(trump) || hand.hasJoker());
      }
      var high = HighNoTrumpPlan.find(hand);
      if (high.filter(plan -> plan.canRun(hand)
          || plan.competitiveShape(hand) && plan.competitiveCeiling() >= points).isPresent()) {
        return true;
      }
      int controls = FlexibleNoTrumpOpening.ordinaryWins(hand)
          + (hand.hasMighty(trump) ? 1 : 0) + (hand.hasJoker() ? 1 : 0);
      return FlexibleNoTrumpOpening.supportedBySpreadTops(hand, points)
          || controls >= (points + 1) / 2;
    }
    var assessment = SuitBidEvaluator.assess(CandidateResources.from(hand, trump));
    return assessment.canCompete() && assessment.ceilingPoints() >= points;
  }

  private static List<Card> prioritizeBidControls(List<Card> pool, Bid bid) {
    var trump = bid.trump();
    var special = pool.stream()
        .filter(card -> card.equals(Rules.mighty(trump)) || card instanceof Joker)
        .toList();
    int priorityCount = trump == Trump.NO_TRUMP ? (bid.points() + 1) / 2 : bid.points() - 12;
    var priority = pool.stream()
        .filter(StandardCard.class::isInstance)
        .map(StandardCard.class::cast)
        .filter(card -> !special.contains(card))
        .filter(card -> trump == Trump.NO_TRUMP ? card.points() > 0 : trump.matches(card.suit()));
    if (trump == Trump.NO_TRUMP) {
      priority = priority.sorted(Comparator.comparingInt((StandardCard c) -> c.rank().value()).reversed());
    }
    var ordered = new LinkedHashSet<Card>(special);
    priority.limit(Math.min(priorityCount, 10 - special.size())).forEach(ordered::add);
    ordered.addAll(pool);
    return List.copyOf(ordered);
  }

  static Optional<Comparison> specialCompetition(
      BiddingView view, BiddingHand own, List<BidOffer> legal, List<BidOffer> ordinary) {
    if (view.hand().size() != 10 || view.bidding().highestBid().isEmpty()) {
      return Optional.empty();
    }
    var standing = view.bidding().highestBid().orElseThrow();
    var bid = ((BidOffer) standing.action()).bid();
    boolean defense =
        bid.points() >= 16 && !standing.seat().equals(view.self()) && singletonAceDefense(own, bid);
    var support = BidderSupportPlan.find(own, view.self(), view.bidding().history());
    if (!defense && support.isEmpty()) {
      return Optional.empty();
    }
    var offers = new LinkedHashSet<>(ordinary);
    addSpecialOffers(own, legal, bid, defense, support, offers);
    if (offers.isEmpty()) {
      return Optional.empty();
    }
    var signal = defense ? standing : support.orElseThrow().signal();
    return Optional.of(
        evaluate(
            view,
            signal,
            List.copyOf(offers),
            true,
            support.filter(p -> p.signal().equals(signal) && p.callsNextHonor())));
  }

  private static boolean singletonAceDefense(BiddingHand own, Bid bid) {
    return PublicContractHistory.suitOf(bid.trump())
        .map(suit -> own.holding(suit).size() == 1 && own.holding(suit).contains(Rank.ACE))
        .orElse(false);
  }

  private static void addSpecialOffers(
      BiddingHand own, List<BidOffer> legal, Bid bid, boolean defense,
      Optional<BidderSupportPlan> support, Set<BidOffer> offers) {
    if (defense) {
      // 방어비딩은 성공 상한을 넘더라도 실패 폭이 작은 다른 기루를 찾습니다.
      for (var other : Suit.values()) {
        if (!bid.trump().matches(other) && own.holding(other).size() >= 3) {
          legal.stream()
              .filter(o -> o.bid().trump().matches(other))
              .min(Comparator.comparingInt(o -> o.bid().points()))
              .ifPresent(offers::add);
        }
      }
    }
    if (support.isPresent()) {
      legal.stream()
          .filter(
              o ->
                  o.bid().trump() == Trump.NO_TRUMP
                      && o.bid().points() >= 17
                      && o.bid().points() < 20)
          .min(Comparator.comparingInt(o -> o.bid().points()))
          .ifPresent(offers::add);
      var eighteen = new BidOffer(new Bid(18, Trump.NO_TRUMP));
      if (own.hasMighty(Trump.NO_TRUMP)
          && legal.contains(eighteen)
          && (!support.get().callsNextHonor() || bid.points() >= 18)) {
        offers.add(eighteen);
      }
    }
  }

  static Optional<PublicBid> signal(BiddingView view, BiddingHand own, List<BidOffer> candidates) {
    if (view.hand().size() != 10) {
      return Optional.empty();
    }
    // 손패 평가와 현재 입찰 상한을 통과한 노기루에 대해서만 운영 문양을 확인합니다.
    var primary =
        candidates.stream()
            .filter(c -> c.bid().trump() == Trump.NO_TRUMP)
            .findFirst()
            .flatMap(c -> runningSuit(own, c.bid()));
    var history = view.bidding().history();
    for (int i = history.size() - 1; i >= 0; i--) {
      var entry = history.get(i);
      if (entry.seat().equals(view.self())
          || !(entry.action() instanceof BidOffer offer)
          || offer.bid().points() < 16
          || offer.bid().trump() == Trump.NO_TRUMP) {
        continue;
      }
      var trump = offer.bid().trump();
      if (candidates.stream().anyMatch(c -> c.bid().trump() == trump)
          || primary.filter(trump::matches).isPresent()) {
        return Optional.of(entry);
      }
    }
    return Optional.empty();
  }

  private static Optional<Suit> runningSuit(BiddingHand hand, Bid contract) {
    // 여러 문양의 연속 탑만으로 이 공약을 운영하면 낮은 꼬리패의 승격에 의존하지 않습니다.
    if (FlexibleNoTrumpOpening.supportedBySpreadTops(hand, contract.points())) {
      return Optional.empty();
    }
    var planned = HighNoTrumpPlan.forContract(hand, contract).map(HighNoTrumpPlan::primary);
    if (planned.isPresent()) {
      return planned;
    }
    var primary = NoTrumpPlanner.analyze(hand).primary();
    var holding = hand.ordinaryHolding(primary, Trump.NO_TRUMP);
    return holding.size() >= 4
            && holding.size() > hand.ordinaryTopRunLength(primary, Trump.NO_TRUMP)
        ? Optional.of(primary)
        : Optional.empty();
  }

  static final class Outcomes {

    int deals;
    int successes;
    int backRuns;
    double settlement;

    void add(RoundResult result, double amount) {
      deals++;
      successes += result.succeeded() ? 1 : 0;
      backRuns += result.teamPoints() <= result.contract().points() - 10 ? 1 : 0;
      settlement += amount;
    }
  }

  /** 같은 배분의 후보별 정산을 모아 합계와 추가 인상의 근거를 함께 계산합니다. */
  static final class Estimate {
    final MainSuitRisk risk = new MainSuitRisk();

    void add(AuctionOutcome outcome, boolean allied) {
      risk.record(outcome.lostMain(), outcome.result());
      add(outcome.result(), outcome.settlement(), allied);
    }

    private final Outcomes bidderIsAlly = new Outcomes();
    private final Outcomes bidderIsOpponent = new Outcomes();
    final List<Number> sampleSettlements = new ArrayList<>();

    Outcomes bidderIsAlly() {
      return bidderIsAlly;
    }

    Outcomes bidderIsOpponent() {
      return bidderIsOpponent;
    }

    double total() {
      return bidderIsAlly.settlement + bidderIsOpponent.settlement;
    }

    void add(RoundResult result, double settlement, boolean allied) {
      (allied ? bidderIsAlly : bidderIsOpponent).add(result, settlement);
      sampleSettlements.add(settlement);
    }

    boolean confirmsRaiseOver(Estimate lower) {
      return PairedSettlementComparison.hasClearGain(lower.sampleSettlements, sampleSettlements);
    }
  }

  record Comparison(BiddingAction choice, Map<BiddingAction, Estimate> estimates) {}

  static Comparison evaluate(BiddingView view, PublicBid signal, List<BidOffer> alternatives) {
    return evaluate(view, signal, alternatives, false, Optional.empty());
  }

  private static Comparison evaluate(
      BiddingView view,
      PublicBid signal,
      List<BidOffer> alternatives,
      boolean inferControls,
      Optional<BidderSupportPlan> nextHonor) {
    var seats = view.bidding().participants().seats();
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, seats), Set.copyOf(seats));
    var unseen = DeckFactory.create().stream().filter(c -> !view.hand().contains(c)).toList();
    var random = new Random(view.hand().stream().map(Card::toCode).sorted().toList().hashCode());
    var results = new LinkedHashMap<BiddingAction, Estimate>();
    results.put(BidPass.INSTANCE, new Estimate());
    alternatives.forEach(offer -> results.put(offer, new Estimate()));
    var service = RoundService.strategic();
    for (int sample = 0; sample < DEALS; sample++) {
      if (Thread.currentThread().isInterrupted()) throw new CancellationException();
      var pool = draw(unseen, ((BidOffer) signal.action()).bid(), random, inferControls, nextHonor);
      var hands = dealHands(seats, view.self(), view.hand(), signal.seat(), pool);
      for (var entry : results.entrySet()) {
        var action = entry.getKey();
        var outcome = playQuickAward(view, AuctionContinuation.allPass(view, action), order,
            hands, pool.subList(40, 43), service);
        var result = outcome.result();
        boolean allied =
            onDeclarerTeam(result, view.self()) == onDeclarerTeam(result, signal.seat());
        entry.getValue().add(outcome, allied);
      }
    }
    // 프렌드가 될 가능성과 야당일 때의 큰 손실은 실제 표본 빈도대로 평균에 포함합니다.
    return new Comparison(bestChoice(results), Map.copyOf(results));
  }

  record AuctionOutcome(
      RoundResult result, double settlement, AuctionContinuation.Outcome auction,
      List<Bid> contractHistory, boolean lostMain) {}

  static AuctionOutcome playAward(
      BiddingView view, BiddingAction action, PlayOrder order, Map<Seat, List<Card>> hands,
      List<Card> kitty, RoundService service, Function<BiddingView, BiddingAction> reaction) {
    var auction = AuctionContinuation.finish(view, action, hands, reaction);
    var round = RoundState.start(order, auction.award(), hands, kitty, auction.bidding().history());
    try (var draw = ChipEvaluation.withDraw(hands, kitty)) {
      return settleAward(view, service, auction, round);
    }
  }

  static AuctionOutcome playQuickAward(
      BiddingView view, AuctionContinuation.Outcome auction, PlayOrder order,
      Map<Seat, List<Card>> hands, List<Card> kitty, RoundService service) {
    return playQuickAward(view, auction, order, hands, kitty, service, false);
  }

  private static AuctionOutcome playQuickAward(
      BiddingView view, AuctionContinuation.Outcome auction, PlayOrder order,
      Map<Seat, List<Card>> hands, List<Card> kitty, RoundService service, boolean holdContract) {
    return playQuickAward(view, auction, order, hands, kitty, service, holdContract, null);
  }

  private static AuctionOutcome playQuickAward(
      BiddingView view, AuctionContinuation.Outcome auction, PlayOrder order,
      Map<Seat, List<Card>> hands, List<Card> kitty, RoundService service,
      boolean holdContract, Bid studyBeforeKitty) {
    var award = auction.award();
    var history = auction.bidding().history();
    var round = RoundState.start(order, award, hands, kitty, history);
    long start = AuctionDiagnostics.start();
    try {
      // 공개 전환은 열 장으로 정하고, 가상 바닥에서는 그 공약의 준비만 근사합니다.
      var offered = award.contract();
      var before = studyBeforeKitty != null ? studyBeforeKitty : holdContract ? offered
          : award.declarer().equals(view.self()) && NoTrumpRebidPaths.enabled()
              && NoTrumpRebidPaths.matchesAward(offered, award.declarer(), history)
          ? quickBeforeKitty(hands.get(award.declarer()), offered, award.declarer(), history)
          : PreparationPlanner.beforePublicBid(
              BiddingHand.from(hands.get(award.declarer())), offered, offered, award.declarer(), history)
              .orElse(offered);
      if (!before.equals(offered)) round.reviseContract(award.declarer(), before);
      round.takeKitty(award.declarer());
    } finally {
      AuctionDiagnostics.end(AuctionDiagnostics.Phase.BEFORE_KITTY, start);
    }
    try (var draw = ChipEvaluation.withDraw(hands, kitty)) {
      long discardStart = AuctionDiagnostics.start();
      try (var immediate = ChipEvaluation.roundOnly();
          var preparing = ChipEvaluation.preparing(award.declarer())) {
        var plan = holdContract
            ? SAMPLED_PREPARATION.chooseSampledKeeping(round.discardView(award.declarer()))
            : SAMPLED_PREPARATION.chooseSampled(round.discardView(award.declarer()), round.contractHistory());
        if (award.declarer().equals(view.self())) {
          plan = SAMPLED_PREPARATION.withOptionalNoTrumpPlans(round.discardView(award.declarer()),
              round.contractHistory(), plan, true);
        }
        mighty.ai.evaluation.PreparedRoundEvaluator.applyPreparation(round, plan);
      } finally {
        AuctionDiagnostics.end(AuctionDiagnostics.Phase.DISCARD, discardStart);
      }
      return settleAward(view, service, auction, round);
    }
  }

  private static Bid quickBeforeKitty(List<Card> cards, Bid award, Seat seat, List<PublicBid> history) {
    try (var preparing = ChipEvaluation.preparing(seat)) {
      return SAMPLED_PREPARATION.beforeKittyContract(cards, award, award, seat, history);
    }
  }

  private static AuctionOutcome settleAward(
      BiddingView view, RoundService service, AuctionContinuation.Outcome auction, RoundState round) {
    final RoundResult result;
    try (var immediate = ChipEvaluation.roundOnly();
        var preparation = ChipEvaluation.preparing(round.declarer())) {
      result = settleRound(round, service);
    }
    var settlement = ChipEvaluation.bidScore(
        result, round.friendSelection().orElseThrow() == SpecialFriend.NONE, view.self());
    var diagnostics = AuctionDiagnostics.active();
    if (diagnostics != null && result.declarer().equals(view.self())) {
      mighty.ai.evaluation.FriendTrumpEntryAudit.observe(result, round.history())
          .ifPresent(stage -> diagnostics.friendEntry(result.contract(), stage, settlement, result.succeeded()));
    }
    return new AuctionOutcome(result, settlement, auction, round.contractHistory(),
        result.declarer().equals(view.self()) && MainSuitRisk.collapsed(result, round.history()));
  }

  private static RoundResult settleRound(RoundState round, RoundService service) {
    if (AuctionDiagnostics.active() == null) return service.playToEnd(round);
    for (int step = 0; round.phase() != GamePhase.FINISHED; step++) {
      if (Thread.currentThread().isInterrupted()) throw new CancellationException();
      if (step >= 3 + GameMode.PLAYING_PLAYER_COUNT * TrickNumber.LAST) {
        throw new IllegalStateException("한 판의 최대 진행 횟수를 초과했습니다.");
      }
      var phase = AuctionDiagnostics.Phase.valueOf(round.phase().name());
      long start = AuctionDiagnostics.start();
      try {
        service.advance(round);
      } finally {
        AuctionDiagnostics.end(phase, start);
      }
    }
    AuctionDiagnostics.count(AuctionDiagnostics.Counter.ROUNDS, 1);
    return round.result().orElseThrow();
  }

  static BiddingAction bestChoice(Map<BiddingAction, Estimate> results) {
    BiddingAction best = BidPass.INSTANCE;
    for (var entry : results.entrySet()) {
      if (entry.getKey() instanceof BidOffer proposed
          && results.entrySet().stream()
              .anyMatch(
                  lower ->
                      lower.getKey() instanceof BidOffer available
                          && available.bid().trump() == proposed.bid().trump()
                          && available.bid().points() < proposed.bid().points()
                          && !entry.getValue().confirmsRaiseOver(lower.getValue()))) {
        continue;
      }
      if (entry.getValue().total() > results.get(best).total()) {
        best = entry.getKey();
      }
    }
    return checkMainSuit(best, results);
  }

  static BiddingAction checkMainSuit(BiddingAction best, Map<BiddingAction, Estimate> results) {
    var winner = results.get(best);
    if (!(best instanceof BidOffer) || winner.sampleSettlements.size() < CONTEST_SCREEN_PER_PROFILE)
      return best;
    var safer = results.entrySet().stream()
        .filter(e -> winner.risk.needsConfirmationOver(e.getValue().risk))
        .max(Comparator.comparingDouble(e -> e.getValue().total()));
    if (safer.isEmpty() || winner.confirmsRaiseOver(safer.get().getValue())) return best;
    if (results.containsKey(BidPass.INSTANCE)
        && results.get(BidPass.INSTANCE).total() >= safer.get().getValue().total())
      return BidPass.INSTANCE;
    return safer.get().getKey();
  }

  private static BiddingAction bestFirstChoice(Map<BiddingAction, Estimate> results) {
    BiddingAction best = results.containsKey(BidPass.INSTANCE)
        ? BidPass.INSTANCE : results.keySet().iterator().next();
    var ordered = results.entrySet().stream()
        .filter(entry -> entry.getKey() instanceof BidOffer)
        .sorted(Comparator.comparingInt(entry -> FirstBidPolicy.stage(((BidOffer) entry.getKey()).bid())))
        .toList();
    for (var entry : ordered) {
      if (!(entry.getKey() instanceof BidOffer offer)
          || entry.getValue().total() <= results.get(best).total()) continue;
      boolean higherStage = best instanceof BidOffer lower
          && FirstBidPolicy.stage(offer.bid()) > FirstBidPolicy.stage(lower.bid());
      if (!higherStage || entry.getValue().confirmsRaiseOver(results.get(best))) {
        best = offer;
      }
    }
    return checkMainSuit(best, results);
  }

  /** 버리기 뒤 동일한 공개 입찰 조건에서 차상위 납치와 기존 프렌드의 내 정산을 비교합니다. */
  public static FriendSelection preferredFriend(
      FriendView view, BidderSupportPlan plan, FriendSelection usual) {
    var called = new CardFriend(plan.called());
    if (usual.equals(called)) {
      return usual;
    }
    if (FRIEND_CACHE.size() >= 256) {
      FRIEND_CACHE.clear();
    }
    var key = new FriendComparison(view, plan, usual, ChipEvaluation.cacheKey(), mighty.ai.evaluation.EvaluationOptions.snapshot());
    var cached = FRIEND_CACHE.get(key);
    if (cached != null) return cached;
    var completed = compareFriends(view, plan, usual, called);
    var previous = FRIEND_CACHE.putIfAbsent(key, completed);
    return previous == null ? completed : previous;
  }

  private static FriendSelection compareFriends(
      FriendView view, BidderSupportPlan plan, FriendSelection usual, CardFriend called) {
    var seen = new ArrayList<>(view.hand());
    seen.addAll(view.discardedCards());
    var unseen = DeckFactory.create().stream().filter(c -> !seen.contains(c)).toList();
    var random = new Random(seen.stream().map(Card::toCode).sorted().toList().hashCode());
    var seats = new LinkedHashSet<Seat>();
    view.auction().forEach(b -> seats.add(b.seat()));
    seats.add(view.self());
    if (seats.size() > GameMode.PLAYING_PLAYER_COUNT) {
      // 육마 최초 입찰만으로 제외된 자리를 특정할 수 없습니다.
      return usual;
    }
    // 전체 입찰 이력이면 첫 입찰자부터의 원형 순서가 그대로 복원됩니다.
    // 일부 자리만 기록한 입력에서는 나머지 가상 자리를 보충합니다.
    var scoring = ChipEvaluation.current();
    if (scoring != null && scoring.table().active().size() == GameMode.PLAYING_PLAYER_COUNT) {
      var active = scoring.numbering().isEmpty() ? scoring.table().active()
          : java.util.stream.IntStream.range(0, GameMode.PLAYING_PLAYER_COUNT)
              .mapToObj(Seat::new).toList();
      if (!active.containsAll(seats)) return usual;
      seats.addAll(active);
    } else {
      for (int i = 0; seats.size() < GameMode.PLAYING_PLAYER_COUNT; i++) {
        seats.add(new Seat(i));
      }
    }
    var table = List.copyOf(seats);
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, table), seats);
    boolean revisedSignal = NoTrumpRebidRevised.rivalKingSupport(
        BiddingHand.from(view.hand()), view.self(), view.auction(), view.contract(), view.discardedCards())
        .filter(plan::equals).isPresent();
    var service = revisedSignal ? trialService() : RoundService.strategic();
    var usualSettlements = new ArrayList<Integer>();
    var calledSettlements = new ArrayList<Integer>();
    for (int sample = 0; sample < FRIEND_DEALS; sample++) {
      if (Thread.currentThread().isInterrupted()) throw new CancellationException();
      var pool = new ArrayList<>(unseen);
      if (revisedSignal && sample % 4 == 0) {
        // Keep a no-signal sensitivity arm: the bidder is not guaranteed to own K.
        Collections.shuffle(pool, random);
      } else {
        pool = new ArrayList<>(draw(unseen, ((BidOffer) plan.signal().action()).bid(),
            random, true, Optional.of(plan)));
      }
      var hands = dealHands(table, view.self(), view.hand(), plan.signal().seat(), pool);
      for (var friend : List.of(called, usual)) {
        // 버리기·프렌드를 고정하고 플레이부터 실행해야 평가 중 준비 결정을 재호출하지 않습니다.
        var round =
            RoundState.start(
                order,
                new BiddingResult(view.self(), view.contract()),
                hands,
                view.discardedCards(),
                view.auction());
        round.takeKitty(view.self());
        round.discard(view.self(), view.discardedCards());
        round.chooseFriend(view.self(), friend);
        int net;
        try (var allocation = ChipEvaluation.withDraw(hands, view.discardedCards())) {
          net = ChipEvaluation.score(service.playToEnd(round), friend == SpecialFriend.NONE, view.self());
        }
        (friend.equals(called) ? calledSettlements : usualSettlements).add(net);
      }
    }
    return PairedSettlementComparison.hasClearGain(usualSettlements, calledSettlements)
        ? called
        : usual;
  }

  private static Map<Seat, List<Card>> dealHands(
      List<Seat> seats, Seat self, List<Card> own, Seat bidder, List<Card> pool) {
    var hands = new HashMap<Seat, List<Card>>();
    hands.put(self, own);
    hands.put(bidder, List.copyOf(pool.subList(0, 10)));
    int offset = 10;
    for (var seat : seats) {
      if (!hands.containsKey(seat)) {
        hands.put(seat, List.copyOf(pool.subList(offset, offset + 10)));
        offset += 10;
      }
    }
    return hands;
  }

  private static boolean onDeclarerTeam(RoundResult result, Seat seat) {
    return result.declarer().equals(seat) || result.friend().filter(seat::equals).isPresent();
  }

  private static List<Card> draw(
      List<Card> unseen,
      Bid signal,
      Random random,
      boolean inferControls,
      Optional<BidderSupportPlan> nextHonor) {
    var pool = new ArrayList<>(unseen);
    if (signal.points() < 16) {
      // 낮은 문양 입찰에는 강제 첫 공약도 있으므로 특정 기루 장수나 탑을 전제하지 않습니다.
      Collections.shuffle(pool, random);
      return pool;
    }
    List<Card> closest = null;
    int best = Integer.MIN_VALUE;
    int plausible = 0;
    for (int attempt = 0; attempt < DRAW_LIMIT; attempt++) {
      Collections.shuffle(pool, random);
      var hand = BiddingHand.from(pool.subList(0, 10));
      var suit = CandidateResources.from(hand, signal.trump());
      var assessment = SuitBidEvaluator.assess(suit);
      boolean qualifies = assessment.canCompete() && assessment.ceilingPoints() >= signal.points();
      if (qualifies && (!inferControls || signal.points() < 17)) {
        return pool;
      }
      // 고공약을 설명할 수 있는 두 가상 패 중 초구와 조커 대응 수단이 나은 쪽을 씁니다.
      // 특정 A나 총의 소유를 강제하지 않으며 어느 공약을 시험하든 같은 배분을 사용합니다.
      int strength;
      if (qualifies) {
        plausible++;
        int opening = suit.hasSideOpening() || suit.mighty() ? 1 : 0;
        int jokerControl = suit.joker() || hand.hasGun(signal.trump()) ? 1 : 0;
        strength = 10000 + opening + jokerControl;
      } else {
        strength = assessment.ceilingPoints() * 100 + suit.length() * 10 + suit.pointsAtTop();
      }
      if (nextHonor.isPresent()) {
        // 외부 차상위 한 장만으로 고공약을 설명하지 않습니다. 문양 길이, 상위 연결,
        // 별도 초구를 함께 본 뒤 가장 가까운 배분을 쓰며 카드 주인을 고정하지 않습니다.
        var target = nextHonor.get().called();
        int run = hand.holding(target.suit()).consecutiveFrom(target.rank());
        strength = strength * 4 + run * 12 + (suit.hasSideOpening() ? 5 : 0);
      }
      if (strength > best) {
        best = strength;
        closest = List.copyOf(pool);
      }
      if (plausible == 2) {
        break;
      }
    }
    return closest;
  }
}
