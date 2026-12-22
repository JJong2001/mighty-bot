package mighty.ai.bidding;
import mighty.game.round.ChipEvaluation;

import java.time.Duration;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.LongConsumer;
import java.util.stream.Stream;
import mighty.ai.bidding.BidExpectedScoreEvaluator.ScoreSamples;
import mighty.ai.planning.HighNoTrumpPlan;
import mighty.ai.planning.NamedKingEntryPlan;
import mighty.ai.planning.SpreadNoTrumpPlan;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.BiddingAction;
import mighty.game.bidding.LegalBiddingActions;
import mighty.game.bidding.PublicBid;
import mighty.game.observation.BiddingView;
import mighty.model.Trump;
import mighty.model.Suit;
import mighty.model.StandardCard;
import mighty.game.rule.Rules;

/** 자발적 입찰 자격과 강제 첫 공약을 분리하고 운영 가능한 후보만 경쟁시킵니다. */
public final class RuleBiddingPolicy implements BiddingPolicy {

  private static final Duration BIDDING_LIMIT = Duration.ofSeconds(30);
  private static final ScheduledThreadPoolExecutor EXTRA_TIMER = extraTimer();

  private static ScheduledThreadPoolExecutor extraTimer() {
    var timer = new ScheduledThreadPoolExecutor(1, work -> {
      var thread = new Thread(work, "mighty-bidding-extra-limit");
      thread.setDaemon(true);
      return thread;
    });
    timer.setRemoveOnCancelPolicy(true);
    return timer;
  }
  private static final Comparator<Candidate> CANDIDATE_ORDER =
      Comparator.comparingInt(Candidate::highestSuccessScore)
          .thenComparingInt(candidate -> candidate.assessment().preference())
          .thenComparingInt(candidate -> -candidate.offer().bid().points());
  private static final Comparator<ScoredCandidate> SCORE_ORDER =
      Comparator.comparingDouble((ScoredCandidate candidate) -> candidate.samples().mean())
          .thenComparing(ScoredCandidate::candidate, CANDIDATE_ORDER);

  private final RuleDealMissPolicy dealMiss = new RuleDealMissPolicy();
  private final BiddingHandEvaluator evaluator = new BiddingHandEvaluator();
  private final BidExpectedScoreEvaluator expectedScores = new BidExpectedScoreEvaluator();
  private final long biddingLimitNanos;
  private final int weakFifteenPercent;

  public RuleBiddingPolicy() {
    this(BIDDING_LIMIT);
  }

  RuleBiddingPolicy(Duration biddingLimit) {
    this(biddingLimit, -1);
  }

  private RuleBiddingPolicy(Duration biddingLimit, int weakFifteenPercent) {
    biddingLimitNanos = biddingLimit.toNanos();
    this.weakFifteenPercent = weakFifteenPercent;
  }

  /** 실험군은 기존 문양 위장을 모두 끕니다. 일반 생성자의 실전 정책은 그대로 사용합니다. */
  public static RuleBiddingPolicy experimentalWeakFifteen() {
    return experimentalWeakFifteen(0);
  }

  public static RuleBiddingPolicy experimentalWeakFifteen(int percent) {
    return experimentalWeakFifteen(percent, BIDDING_LIMIT);
  }

  static RuleBiddingPolicy experimentalWeakFifteen(int percent, Duration limit) {
    if (percent != 0 && percent != 10 && percent != 20) {
      throw new IllegalArgumentException("실험 혼합률은 0, 10, 20 중 하나여야 합니다.");
    }
    return new RuleBiddingPolicy(limit, percent);
  }

  private record Candidate(BidOffer offer, BidAssessment assessment) {

    int highestSuccessScore() {
      int contractCeiling = assessment.ceilingPoints();
      int base = Math.max(0, contractCeiling - 6);
      int multiplier = assessment.trump() == Trump.NO_TRUMP ? 2 : 1;
      if (contractCeiling == Bid.MAX_POINTS) {
        multiplier *= 2;
      }
      return base * multiplier;
    }
  }

  private record ScoredCandidate(Candidate candidate, ScoreSamples samples) {

    BidOffer offer() {
      return candidate.offer();
    }
  }

  @Override
  public BiddingAction choose(BiddingView view) {
    return choose(view, null);
  }

  BiddingAction choose(BiddingView view, AuctionDiagnostics trace) {
    return chooseUntil(view, System.nanoTime() + biddingLimitNanos, trace);
  }

  /** Uses the request deadline, including any time spent waiting for a worker. */
  public BiddingAction chooseUntil(BiddingView view, long requestDeadline) {
    long now = System.nanoTime();
    long deadline = now + Math.min(biddingLimitNanos, requestDeadline - now);
    return chooseUntil(view, deadline, null);
  }

  private BiddingAction chooseUntil(BiddingView view, long deadline, AuctionDiagnostics trace) {
    var logger = java.util.logging.Logger.getLogger("mighty.ai.contract");
    if (trace == null && !logger.isLoggable(java.util.logging.Level.FINE)) {
      return decide(view, deadline, null);
    }
    var diagnostics = trace == null ? new AuctionDiagnostics() : trace;
    var chosen = decide(view, deadline, diagnostics);
    logger.fine(() -> "AUCTION_RESULT " + diagnostics.outcomes(
        LegalBiddingActions.bidAndPassActions(view.bidding()), chosen));
    return chosen;
  }

  private BiddingAction decide(BiddingView view, long deadline, AuctionDiagnostics trace) {
    Objects.requireNonNull(view);
    if (dealMiss.shouldDeclare(view)) {
      return mighty.game.bidding.DealMiss.INSTANCE;
    }
    BiddingHand hand = BiddingHand.from(view.hand());
    var fallback =
        new AtomicReference<BiddingAction>(
            view.bidding().history().isEmpty() ? forcedOpening(hand) : BidPass.INSTANCE);
    var entry = weakFifteenPercent < 0
        ? PersonalSuitEntry.decision(view, hand) : Optional.<BiddingAction>empty();
    var split = entry.flatMap(action -> PersonalSuitEntry.splitOpening(view, hand, action));
    split.ifPresent(fallback::set);
    if (deadline - System.nanoTime() <= 0) return fallback.get();
    if (entry.isPresent() && split.isEmpty()) return entry.orElseThrow();
    var job = new AtomicReference<FutureTask<BiddingAction>>();
    var extraAlarm = new AtomicReference<ScheduledFuture<?>>();
    var extraExpired = new AtomicBoolean();
    LongConsumer shorten = until -> {
      if (until >= deadline || Thread.currentThread().isInterrupted()) return;
      var prior = extraAlarm.getAndSet(EXTRA_TIMER.schedule(() -> {
        extraExpired.set(true);
        job.get().cancel(true);
      }, Math.max(0, until - System.nanoTime()), TimeUnit.NANOSECONDS));
      if (prior != null) prior.cancel(false);
    };
    var chipFrame = ChipEvaluation.current();
    var task = new FutureTask<>(() -> {
      AuctionDiagnostics.enter(trace);
      try (var scoring = ChipEvaluation.bind(chipFrame)) {
        if (split.isPresent()) {
          return ContestedSuitAuction.splitFifteenOpening(
              view, split.orElseThrow(), fallback, deadline, shorten);
        }
        return choose(view, hand, fallback, deadline, shorten);
      } finally {
        AuctionDiagnostics.exit();
      }
    });
    job.set(task);
    var worker = new Thread(task, "mighty-bidding");
    if (trace != null) trace.worker = worker;
    worker.setDaemon(true);
    worker.start();
    try {
      var result = task.get(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
      if (weakFifteenPercent > 0 && result == BidPass.INSTANCE
          && !extraExpired.get() && System.nanoTime() < deadline) {
        var candidate = WeakFifteenExperiment.candidate(view, hand);
        if (candidate.isPresent()
            && System.nanoTime() < deadline
            && WeakFifteenExperiment.accepts(weakFifteenPercent, openingRoll(view))) {
          return candidate.orElseThrow();
        }
      }
      return result;
    } catch (TimeoutException expired) {
      if (trace != null) trace.stop = AuctionDiagnostics.Stop.HARD_LIMIT;
      task.cancel(true);
      return fallback.get();
    } catch (CancellationException cancelled) {
      if (!extraExpired.get()) throw cancelled;
      if (trace != null) trace.stop = AuctionDiagnostics.Stop.EXTRA_LIMIT;
      return fallback.get();
    } catch (InterruptedException interrupted) {
      task.cancel(true);
      Thread.currentThread().interrupt();
      throw new CancellationException("입찰 계산이 취소됐습니다.");
    } catch (ExecutionException failed) {
      if (failed.getCause() instanceof RuntimeException cause) throw cause;
      if (failed.getCause() instanceof Error cause) throw cause;
      throw new IllegalStateException("입찰 계산에 실패했습니다.", failed.getCause());
    } finally {
      var alarm = extraAlarm.get();
      if (alarm != null) alarm.cancel(false);
    }
  }

  static boolean defendingFifteenNoTrump(BiddingView view, PublicBid standing) {
    if (standing.seat().equals(view.self()) || !(standing.action() instanceof BidOffer top)
        || top.bid().points() != 16 || top.bid().trump() == Trump.NO_TRUMP) return false;
    return view.bidding().history().stream().anyMatch(entry -> entry.seat().equals(view.self())
        && entry.action() instanceof BidOffer own && own.bid().points() == 15
        && own.bid().trump() == Trump.NO_TRUMP);
  }

  // Keep genuine rebids alongside the controlled 16NT and planned suit alternatives.
  static List<BidOffer> defenseOffers(BiddingView view, BiddingHand hand,
      EarlyAuctionPlan.HandPlan plan, List<BidOffer> legal) {
    boolean controls = hand.hasMighty(Trump.NO_TRUMP) && hand.hasJoker();
    var main = plan.main();
    var offers = new LinkedHashSet<>(new FirstBidPolicy(hand).genuineOffers(legal));
    if (!hand.hasJoker() && (!main.canCompete() || main.ceilingPoints() < 16)) return List.copyOf(offers);
    var raises = ContestedSuitAuction.raiseOffers(
        view, hand, view.bidding().highestBid().orElseThrow(), legal);
    legal.stream().filter(o -> o.bid().trump() == Trump.NO_TRUMP && o.bid().points() == 16)
        .filter(o -> controls || raises.contains(o)).findFirst().ifPresent(offers::add);
    raises.stream().filter(o -> o.bid().points() == 17 && o.bid().trump() != Trump.NO_TRUMP)
        .filter(o -> controls || o.bid().trump() == main.trump())
        .max(Comparator.comparing((BidOffer o) -> o.bid().trump() == main.trump())
            .thenComparingInt(o -> hand.trumpCount(o.bid().trump())))
        .ifPresent(offers::add);
    return List.copyOf(offers);
  }

  /** First response only. This adds a candidate, never a bid or opening shortcut. */
  static Optional<BidOffer> namedKingCounterOffer(BiddingView view, PublicBid standing,
      List<BidOffer> legal, java.util.Collection<BidOffer> existing) {
    if (standing.seat().equals(view.self())
        || !(standing.action() instanceof BidOffer rival)
        || rival.bid().points() != 16 || rival.bid().trump() == Trump.NO_TRUMP
        || view.bidding().hasOffered(view.self())
        || view.bidding().participants().format() != mighty.game.deal.DealFormat.FIVE_PLAYER_OPENING
        || view.bidding().history().stream().filter(bid -> bid.seat().equals(standing.seat())
            && bid.action() instanceof BidOffer).count() != 1) return Optional.empty();
    var cards = view.hand();
    return legal.stream()
        .filter(o -> o.bid().points() == 17 && o.bid().trump() != Trump.NO_TRUMP)
        .filter(o -> existing.stream().noneMatch(before -> before.bid().trump() == o.bid().trump()))
        .filter(o -> ordinaryTrumps(cards, o.bid().trump()) >= 4)
        .filter(o -> NamedKingEntryPlan.candidates(cards, List.of(), o.bid().trump(),
            Suit.valueOf(o.bid().trump().name())).findFirst().isPresent())
        .max(Comparator.comparingLong((BidOffer o) -> ordinaryTrumps(cards, o.bid().trump())));
  }

  static Optional<BidOffer> recoveryNoTrumpOffer(BiddingView view, List<BidOffer> legal,
      java.util.Collection<BidOffer> existing) {
    if (view.bidding().hasOffered(view.self())
        || view.bidding().participants().format() != mighty.game.deal.DealFormat.FIVE_PLAYER_OPENING
        || !LegalBiddingActions.bidAndPassActions(view.bidding()).contains(BidPass.INSTANCE))
      return Optional.empty();
    var standing = view.bidding().highestBid();
    if (standing.isEmpty() || standing.get().seat().equals(view.self())
        || !(standing.get().action() instanceof BidOffer rival)
        || rival.bid().trump() == Trump.NO_TRUMP || rival.bid().points() > 16)
      return Optional.empty();
    var candidate = new BidOffer(new Bid(Math.max(15, rival.bid().points()), Trump.NO_TRUMP));
    if (rival.bid().points() < 16
        ? existing.stream().anyMatch(offer -> offer.bid().trump() == Trump.NO_TRUMP)
        : existing.contains(candidate)) return Optional.empty();
    return legal.contains(candidate) && FlexibleNoTrumpOpening.recoverableFirstTrickOrToss(view)
        ? Optional.of(candidate) : Optional.empty();
  }

  // A single already-made genuine suit bid does not commit us to a bidding war.
  // Reopen only the same-height NT and a few plausible one-step suited options.
  static List<BidOffer> recoveryReentryOffers(BiddingView view, List<BidOffer> legal) {
    var state = view.bidding();
    if (state.participants().format() != mighty.game.deal.DealFormat.FIVE_PLAYER_OPENING
        || state.currentSeat().filter(view.self()::equals).isEmpty()
        || !LegalBiddingActions.bidAndPassActions(state).contains(BidPass.INSTANCE)) return List.of();
    var standing = state.highestBid().orElse(null);
    if (standing == null || standing.seat().equals(view.self())
        || !(standing.action() instanceof BidOffer rival) || rival.bid().trump() == Trump.NO_TRUMP
        || rival.bid().points() < 16 || rival.bid().points() > 17) return List.of();
    var own = state.history().stream().filter(entry -> entry.seat().equals(view.self()))
        .filter(entry -> entry.action() instanceof BidOffer)
        .map(entry -> ((BidOffer) entry.action()).bid()).toList();
    var hand = BiddingHand.from(view.hand());
    var policy = new FirstBidPolicy(hand);
    if (own.size() != 1 || own.get(0).trump() == Trump.NO_TRUMP || own.get(0).points() < 15
        || !policy.genuine(own.get(0))) return List.of();
    boolean canInviteRival = AuctionDealWeights.contextualEnabled()
        && hand.hasMighty(Trump.NO_TRUMP) && !hand.hasJoker()
        && FlexibleNoTrumpOpening.ordinaryWins(hand) >= 3
        && java.util.Arrays.stream(Suit.values())
            .filter(s -> hand.ordinaryTopRunLength(s, Trump.NO_TRUMP) > 0).count() >= 2;
    if (!canInviteRival && !FlexibleNoTrumpOpening.recoverableFirstTrickOrToss(view)) return List.of();
    var counter = new BidOffer(new Bid(rival.bid().points(), Trump.NO_TRUMP));
    if (!legal.contains(counter)) return List.of();
    var offers = new java.util.ArrayList<BidOffer>();
    offers.add(counter);
    legal.stream().filter(o -> o.bid().trump() != Trump.NO_TRUMP
            && o.bid().points() == rival.bid().points() + 1 && policy.genuine(o.bid()))
        .sorted(Comparator.<BidOffer>comparingLong(o -> ordinaryTrumps(view.hand(), o.bid().trump())).reversed())
        .limit(2).forEach(offers::add);
    return List.copyOf(offers);
  }

  private static long ordinaryTrumps(List<mighty.model.Card> cards, Trump trump) {
    return cards.stream().filter(c -> c instanceof StandardCard card && trump.matches(card.suit())
        && !card.equals(Rules.mighty(trump))).count();
  }

  private BiddingAction choose(
      BiddingView view, BiddingHand hand, AtomicReference<BiddingAction> fallback, long deadline,
      LongConsumer shorten) {
    List<BidOffer> legal =
        LegalBiddingActions.bidAndPassActions(view.bidding()).stream()
            .filter(BidOffer.class::isInstance)
            .map(BidOffer.class::cast)
            .toList();
    if (legal.isEmpty()) return BidPass.INSTANCE;
    var standing = view.bidding().highestBid();
    Bid publicBid = standing.map(entry -> ((BidOffer) entry.action()).bid()).orElse(null);
    var priority = standing.flatMap(top -> NoTrumpRebidRevised.priorityResponse(view, top, legal));
    if (priority.isPresent()) {
      var choice = priority.orElseThrow();
      logCandidates(List.of(choice));
      fallback.set(choice);
      return choice;
    }
    var revision = standing.flatMap(top -> NoTrumpRebidRevised.atDecision(view, top));
    if (revision.isPresent()) {
      var pertinent = standing.orElseThrow();
      var established = publicBid.points() == 16
          ? defenseOffers(view, hand, EarlyAuctionPlan.assess(hand), legal)
          : List.<BidOffer>of();
      var options = NoTrumpRebidRevised.offers(revision.orElseThrow(), publicBid, legal, established);
      if (!options.isEmpty()) {
        logCandidates(options);
        return ContestedSuitAuction.evaluateDefense(
            view, pertinent, options, fallback, deadline, shorten, true).choice();
      }
    }
    if (NoTrumpRebidPaths.enabled() && standing.isPresent() && view.hand().size() == 10
        && view.bidding().participants().format() == mighty.game.deal.DealFormat.FIVE_PLAYER_OPENING
        && defendingFifteenNoTrump(view, standing.get())) {
      var established = defenseOffers(view, hand, EarlyAuctionPlan.assess(hand), legal);
      if (NoTrumpRebidPaths.eligible(hand) || established.contains(new BidOffer(NoTrumpRebidPaths.SIXTEEN))) {
        var options = NoTrumpRebidPaths.offers(hand, legal, established);
        logCandidates(options);
        return ContestedSuitAuction.evaluateDefense(
            view, standing.get(), options, fallback, deadline, shorten, true).choice();
      }
    }
    if (publicBid != null && publicBid.points() >= 15
        && view.bidding().participants().format() == mighty.game.deal.DealFormat.SIX_PLAYER_OPENING) {
      // 첫 육마는 아직 플레이할 다섯 자리와 바닥 세 장이 확정되지 않았습니다.
      return AuctionContinuation.lightPolicy(view.self()).apply(view);
    }
    boolean first = !view.bidding().hasOffered(view.self());
    if (view.bidding().participants().format() == mighty.game.deal.DealFormat.FIVE_PLAYER_OPENING
        && view.hand().size() == 10 && weakFifteenPercent < 0) {
      var personal = controlledEntry(view, hand, publicBid, legal, first);
      if (personal.isPresent()) return personal.get();
    }
    if (first && (publicBid == null || publicBid.points() <= 16)
        && view.bidding().participants().format()
            == mighty.game.deal.DealFormat.FIVE_PLAYER_OPENING) {
      var policy = new FirstBidPolicy(hand);
      var candidates = policy.genuineOffers(legal);
      var kittyDevelopment = policy.kittyDevelopmentOffer(legal, candidates);
      if (kittyDevelopment.isEmpty() && (publicBid == null || publicBid.points() <= 15))
        kittyDevelopment = recoveryNoTrumpOffer(view, legal, candidates);
      if (publicBid == null || publicBid.points() < 15) {
        candidates = policy.openingOffers(candidates);
      }
      kittyDevelopment.ifPresent(o -> AuctionDiagnostics.offered(List.of(o)));
      logCandidates(candidates);
      if (publicBid == null || publicBid.points() < 15) {
        if (candidates.isEmpty() && kittyDevelopment.isEmpty()) {
          return publicBid == null ? forcedOpening(hand) : BidPass.INSTANCE;
        }
        if (candidates.isEmpty() && publicBid == null) fallback.set(forcedOpening(hand));
        return ContestedSuitAuction.evaluateFirst(
            view, candidates, kittyDevelopment, policy, fallback, deadline, shorten, weakFifteenPercent < 0);
      }
      var offers = new LinkedHashSet<>(candidates);
      ContestedSuitAuction.raiseOffers(view, hand, standing.orElseThrow(), legal).stream()
          .filter(offer -> offer.bid().points() <= 17)
          .filter(offer -> policy.genuine(offer.bid())
              || offer.bid().trump() == Trump.NO_TRUMP && offer.bid().points() >= 17
              || offer.bid().trump() != Trump.NO_TRUMP
                  && offer.bid().points() == 16 && publicBid.points() == 15
                  && policy.restoreDisguise(offer.bid()).isEmpty())
          .filter(offer -> offers.stream().noneMatch(bid -> bid.bid().trump() == offer.bid().trump()))
          .forEach(offers::add);
      var recovery = publicBid.points() == 16
          ? recoveryNoTrumpOffer(view, legal, offers) : Optional.<BidOffer>empty();
      var promotionCounter = namedKingCounterOffer(view, standing.orElseThrow(), legal, offers);
      promotionCounter.ifPresent(offers::add);
      boolean strictRecovery = recovery.filter(o -> o.bid().points() == 16).isPresent();
      if (strictRecovery) {
        var compared = new LinkedHashSet<>(offers);
        recovery.ifPresent(compared::add);
        logCandidates(compared);
        // Compare the extra 16NT (and any competing 17NT) with the same
        // opponent continuation, including when we do not hold Joker.
        var verified = ContestedSuitAuction.evaluateRecoveryContest(
            view, standing.orElseThrow(), List.copyOf(compared), fallback, deadline);
        if (verified.isPresent()) return verified.orElseThrow();
      }
      if (promotionCounter.isPresent()) {
        logCandidates(offers);
        return ContestedSuitAuction.evaluateNamedKingCounter(
            view, standing.orElseThrow(), List.copyOf(offers), fallback, deadline, shorten).choice();
      }
      logCandidates(offers);
      if (offers.isEmpty() && kittyDevelopment.isEmpty()) return BidPass.INSTANCE;
      return ContestedSuitAuction.evaluateFirst(
          view, List.copyOf(offers), kittyDevelopment, policy, fallback, deadline, shorten,
          weakFifteenPercent < 0);
    }
    if (!first && standing.isPresent()) {
      var recovery = recoveryReentryOffers(view, legal);
      if (!recovery.isEmpty()) {
        logCandidates(recovery);
        var verified = ContestedSuitAuction.evaluateRecoveryContest(
            view, standing.orElseThrow(), recovery, fallback, deadline);
        if (verified.isPresent()) return verified.orElseThrow();
      }
    }
    boolean defending = standing.isPresent() && defendingFifteenNoTrump(view, standing.get())
        && view.bidding().participants().format() == mighty.game.deal.DealFormat.FIVE_PLAYER_OPENING;
    if (defending && hand.hasJoker()) {
      var defense = defenseOffers(view, hand, EarlyAuctionPlan.assess(hand), legal);
      logCandidates(defense);
      if (defense.isEmpty()) return BidPass.INSTANCE;
      return ContestedSuitAuction.evaluateDefense(
          view, standing.get(), defense, fallback, deadline, shorten).choice();
    }
    if (publicBid == null || publicBid.points() <= 16) {
      var plan = EarlyAuctionPlan.assess(hand);
      if (plan.applies()) {
        var offer = new FirstBidPolicy(hand).genuineOffers(legal).stream().findFirst();
        if (offer.isEmpty()) {
          // Without the joker, only reopen hands rejected by the ordinary screen.
          if (defending) {
            var defense = defenseOffers(view, hand, plan, legal);
            logCandidates(defense);
            if (!defense.isEmpty()) return ContestedSuitAuction.evaluateDefense(
                view, standing.orElseThrow(), defense, fallback, deadline, shorten).choice();
          }
          return view.bidding().history().isEmpty() ? forcedOpening(hand) : BidPass.INSTANCE;
        }
        logCandidates(List.of(offer.get()));
        if (publicBid == null || publicBid.points() < 15) {
          return offer.get();
        }
        return ContestedSuitAuction.evaluateStanding(
            view, standing.orElseThrow(), List.of(offer.get()), fallback, deadline, shorten).choice();
      }
    }
    if (first && publicBid != null && publicBid.points() >= 17
        && publicBid.trump() != Trump.NO_TRUMP && standing.isPresent()
        && !standing.get().seat().equals(view.self())) {
      // 비교가 시간 내 끝나지 않으면 확인되지 않은 17노를 자동 선언하지 않는다.
      var comparison = ContestedSuitAuction.specialCompetition(view, hand, legal, List.of());
      if (comparison.isPresent()) return comparison.get().choice();
    }
    if (standing.filter(entry -> !entry.seat().equals(view.self()))
        .filter(entry -> ((BidOffer) entry.action()).bid().points() >= 15)
        .isPresent()) {
      var alternatives =
          ContestedSuitAuction.raiseOffers(view, hand, standing.orElseThrow(), legal);
      logCandidates(alternatives);
      if (alternatives.isEmpty()) return BidPass.INSTANCE;
      return ContestedSuitAuction.evaluateStanding(
          view, standing.orElseThrow(), alternatives, fallback, deadline, shorten).choice();
    }
    var assessments = evaluator.assess(hand);
    var contenders =
        assessments.stream()
            .filter(BidAssessment::canCompete)
            .flatMap(a -> candidates(a, legal))
            .toList();
    var publicRival =
        standing
            .filter(entry -> !entry.seat().equals(view.self()))
            .filter(
                entry ->
                    ((BidOffer) entry.action()).bid().points() >= 16
                        && ((BidOffer) entry.action()).bid().trump() != Trump.NO_TRUMP);
    var exploration =
        standing.isEmpty() || publicRival.isPresent()
            ? exploreAboveCeiling(hand, assessments, legal, publicRival)
            : List.<BidOffer>of();
    var alternatives = new LinkedHashSet<>(contenders.stream().map(Candidate::offer).toList());
    alternatives.addAll(exploration);
    var offers = List.copyOf(alternatives);
    AuctionDiagnostics.screen(legal, offers, offer -> {
      var bid = offer.bid();
      var plan = assessments.stream().filter(a -> a.trump() == bid.trump()).findFirst();
      if (plan.isEmpty()) return "NOT_ASSESSED";
      var a = plan.get();
      if (!a.canCompete()) return "NO_ENTRY " + a.reasons();
      if (bid.points() < a.openingPoints()) return "BELOW_ENTRY_" + a.openingPoints();
      if (bid.points() > a.ceilingPoints()) return "CEILING_" + a.ceilingPoints();
      return "SAME_TRUMP_LOWER_ENTRY";
    });
    logCandidates(offers);
    var special = ContestedSuitAuction.specialCompetition(view, hand, legal, offers);
    if (special.isPresent()) {
      return special.get().choice();
    }
    var regularOffers = contenders.stream().map(Candidate::offer).toList();
    var contested = ContestedSuitAuction.signal(view, hand, regularOffers);
    if (contested.isPresent()) {
      return ContestedSuitAuction.evaluate(view, contested.get(), offers).choice();
    }
    var usual = ordinaryChoice(view, hand, legal, contenders, fallback);
    fallback.set(usual);
    if (exploration.isEmpty()) {
      return usual;
    }
    if (standing.isEmpty() && usual instanceof BidOffer opening) {
      return compareOpeningChallenge(hand, opening, exploration);
    }
    if (publicRival.isEmpty() || preservesEstablishedFriendPass(view, hand, usual)) {
      return usual;
    }
    if (usual instanceof BidOffer offer) {
      alternatives.add(offer);
    }
    var comparison =
        ContestedSuitAuction.evaluate(view, publicRival.orElseThrow(), List.copyOf(alternatives));
    // 추가 탐색 자체 때문에 이미 상한 안에서 고른 공약을 다른 기본 공약으로 바꾸지 않습니다.
    return exploration.contains(comparison.choice()) ? comparison.choice() : usual;
  }

  // 개인 정책. 공개 입찰과 10장의 회수 구조로 명확한 경계만 결정한다.
  private Optional<BiddingAction> controlledEntry(BiddingView view, BiddingHand hand, Bid rival,
      List<BidOffer> legal, boolean first) {
    var nt = Trump.NO_TRUMP;
    boolean joker = hand.hasJoker();
    boolean mighty = hand.hasMighty(nt);
    int ordinary = FlexibleNoTrumpOpening.ordinaryWins(hand);
    int spades = hand.ordinaryTopRunLength(Suit.SPADE, nt);
    var suits = List.of(Suit.values());
    int longest = suits.stream().mapToInt(s -> hand.holding(s).size()).max().orElse(0);
    long entries = suits.stream().filter(s -> hand.ordinaryTopRunLength(s, nt) > 0).count();
    if (rival == null && view.bidding().history().isEmpty()) {
      if (mighty && joker && ordinary >= 7
          && HighNoTrumpPlan.find(hand).filter(p -> p.tops() >= 4 && spades >= 2
              && hand.holding(p.primary()).size() + hand.holding(Suit.SPADE).size() == 9).isPresent())
        return legalEntry(legal, Bid.MAX_POINTS, nt);
      if (joker && !mighty && spades >= 3 && hand.holding(Suit.SPADE).size() >= 5
          && entries >= 3 && ordinary >= 5) return legalEntry(legal, 15, nt);
      if (!joker && !mighty && !hand.hasGun(nt) && spades >= 4 && entries >= 3
          && hand.holding(Suit.SPADE).size() >= 5) return legalEntry(legal, 15, Trump.SPADE);
    }
    if (rival == null || rival.trump() == nt || rival.points() < 15
        || view.bidding().highestBid().orElseThrow().seat().equals(view.self())) return Optional.empty();
    if (!first) {
      // 내 15노에 대한 16기루 공격. 독립 회수가 충분하면 한 단계만 방어한다.
      // Preserve the settlement comparison for the established spread-NT route.
      if (!SpreadNoTrumpPlan.available(hand)
          && defendingFifteenNoTrump(view, view.bidding().highestBid().orElseThrow())
          && joker && mighty && spades > 0 && ordinary >= 4 && entries >= 3
          && defenseOffers(view, hand, EarlyAuctionPlan.assess(hand), legal).stream()
              .anyMatch(o -> o.bid().equals(new Bid(16, nt)))) return legalEntry(legal, 16, nt);
      return Optional.empty();
    }
    var theirSuit = Suit.valueOf(rival.trump().name());
    int shared = hand.holding(theirSuit).size();
    if (rival.points() == 15) {
      // 상대 주력에 몰리고 별도 장문양과 특수가 없으면 공격을 넘긴다.
      if (!joker && !mighty && shared >= 4 && longest == shared && ordinary <= 3
          && !hand.hasGun(nt) && hand.ordinaryTopRunLength(theirSuit, nt) == 0)
        return Optional.of(BidPass.INSTANCE);
      var assessment = NoTrumpBidEvaluator.assess(CandidateResources.from(hand, nt), List.of());
      if (assessment.canCompete() && assessment.ceilingPoints() == 15 && spades > 0
          && (joker && shared >= 4 && hand.ordinaryTopRunLength(theirSuit, nt) >= 2
              || mighty && !joker && hand.holding(Suit.SPADE).size() >= 5 && shared <= 1))
        return legalEntry(legal, 15, nt);
    }
    if (rival.points() == 16) {
      if (mighty && !joker && shared >= 5 && entries <= 1
          && hand.ordinaryTopRunLength(theirSuit, nt) == 0) return Optional.of(BidPass.INSTANCE);
      if (joker && !mighty && entries >= 3 && ordinary >= 5 && longest <= 3
          && FlexibleNoTrumpOpening.supportedBySpreadTops(hand, 16)) return legalEntry(legal, 16, nt);
    }
    return Optional.empty();
  }

  private static Optional<BiddingAction> legalEntry(List<BidOffer> legal, int points, Trump trump) {
    var offer = new BidOffer(new Bid(points, trump));
    if (!legal.contains(offer)) return Optional.empty();
    AuctionDiagnostics.offered(List.of(offer));
    return Optional.of(offer);
  }

  /** 실제 입찰과 가벼운 가상 반응은 자기 손패와 공개 순서에서 같은 값을 만듭니다. */
  static int openingRoll(BiddingView view) {
    var cards = view.hand().stream().map(card -> card.toCode()).sorted().toList();
    int seed = Objects.hash(cards, view.self().index());
    for (var entry : view.bidding().history()) {
      int action = entry.action() instanceof BidOffer bid
          ? bid.bid().points() * Trump.values().length + bid.bid().trump().ordinal() : 0;
      seed = 31 * seed + Objects.hash(entry.seat().index(), action);
    }
    return openingRoll(seed);
  }

  static int openingRoll(int seed) {
    return new java.util.Random(seed).nextInt(100);
  }

  private static boolean preservesEstablishedFriendPass(
      BiddingView view, BiddingHand hand, BiddingAction usual) {
    if (usual != BidPass.INSTANCE) {
      return false;
    }
    var route = HighNoTrumpPlan.find(hand).filter(plan -> plan.competitiveShape(hand));
    if (route.isEmpty()) {
      return false;
    }
    var standing = ((BidOffer) view.bidding().highestBid().orElseThrow().action()).bid();
    return !route.get().joker() && hand.hasMighty(standing.trump())
        || route.get().joker() && !route.get().mighty() && standing.points() >= 18;
  }

  private BiddingAction ordinaryChoice(
      BiddingView view, BiddingHand hand, List<BidOffer> legal, List<Candidate> contenders,
      AtomicReference<BiddingAction> fallback) {
    var route = HighNoTrumpPlan.find(hand);
    if (route.isPresent() && view.hand().size() == 10 && route.get().competitiveShape(hand)) {
      var plan = route.get();
      Bid standing =
          view.bidding().highestBid().map(entry -> ((BidOffer) entry.action()).bid()).orElse(null);
      boolean competing = standing != null && standing.points() >= 16;
      if (competing
          && !plan.joker()
          && hand.hasMighty(standing.trump())
          && standing.trump() != Trump.NO_TRUMP) {
        return BidPass.INSTANCE;
      }
      if (!competing && plan.hasTwoSources(hand)) {
        return new BidOffer(new Bid(16, plan.suited()));
      }
      int ceiling = SpreadNoTrumpPlan.available(hand) ? 17 : plan.competitiveCeiling();
      boolean signalled =
          plan.hasTwoSources(hand)
              && view.bidding().history().stream()
                  .anyMatch(
                      entry ->
                          entry.seat().equals(view.self())
                              && entry.action() instanceof BidOffer offer
                              && offer.bid().equals(new Bid(16, plan.suited())));
      for (int points = signalled ? 17 : 16; points <= ceiling; points++) {
        var offer = new BidOffer(new Bid(points, Trump.NO_TRUMP));
        if (legal.contains(offer)) {
          return offer;
        }
      }
      return BidPass.INSTANCE;
    }
    var noTrump =
        contenders.stream()
            .filter(candidate -> candidate.offer().bid().trump() == Trump.NO_TRUMP)
            .toList();
    if (!noTrump.isEmpty() && !noTrump.get(0).assessment().compareWithSuitedBids()) {
      // 노기루 성공 운영이 보이면 바닥 뒤 기루 전환 선택권을 남기고 우선 비딩합니다.
      return noTrump.stream().max(CANDIDATE_ORDER).orElseThrow().offer();
    }
    if (!contenders.isEmpty()) {
      return bestScoringOffer(hand, contenders, fallback);
    }
    if (view.bidding().highestBid().isPresent()) {
      return BidPass.INSTANCE;
    }
    // 아무도 입찰하지 않은 첫 차례만 강제로 13을 부릅니다. 경쟁 가능 평가로 재사용하지 않습니다.
    return forcedOpening(hand);
  }

  private static BidOffer forcedOpening(BiddingHand hand) {
    Trump longest =
        java.util.Arrays.stream(Trump.values())
            .filter(trump -> trump != Trump.NO_TRUMP)
            .max(
                Comparator.<Trump>comparingInt(hand::trumpCount)
                    .thenComparingInt(trump -> -trump.ordinal()))
            .orElseThrow();
    return new BidOffer(new Bid(Bid.MIN_POINTS, longest));
  }

  static List<BidOffer> exploreAboveCeiling(
      BiddingHand hand,
      List<BidAssessment> assessments,
      List<BidOffer> legal,
      Optional<PublicBid> rival) {
    if (java.util.Arrays.stream(mighty.model.Suit.values())
                .mapToInt(suit -> hand.holding(suit).size())
                .sum()
            + (hand.hasJoker() ? 1 : 0)
        != 10) {
      return List.of();
    }
    int standing = rival.map(entry -> ((BidOffer) entry.action()).bid().points()).orElse(0);
    var ranked =
        assessments.stream()
            .filter(BidAssessment::canCompete)
            .filter(a -> a.ceilingPoints() >= 15 && a.ceilingPoints() < Bid.MAX_POINTS)
            .filter(a -> standing == 0 || standing >= a.ceilingPoints())
            .filter(
                a ->
                    a.trump() == Trump.NO_TRUMP
                        ? FlexibleNoTrumpOpening.ordinaryWins(hand) >= 4
                            && (hand.hasMighty(Trump.NO_TRUMP) || hand.hasJoker())
                        : hand.trumpCount(a.trump()) >= 5
                            && CandidateResources.from(hand, a.trump()).hasSideOpening())
            .sorted(Comparator.comparingInt(BidAssessment::preference).reversed())
            .toList();
    // 문양 하나와 노기루 하나만, 각 기존 상한의 바로 윗 숫자를 시험합니다.
    var suited =
        ranked.stream()
            .filter(a -> a.trump() != Trump.NO_TRUMP)
            .map(a -> new BidOffer(new Bid(a.ceilingPoints() + 1, a.trump())))
            .filter(legal::contains)
            .findFirst();
    var noTrump =
        ranked.stream()
            .filter(a -> a.trump() == Trump.NO_TRUMP)
            .map(a -> new BidOffer(new Bid(a.ceilingPoints() + 1, a.trump())))
            .filter(legal::contains)
            .findFirst();
    return Stream.concat(suited.stream(), noTrump.stream()).toList();
  }

  private BidOffer compareOpeningChallenge(
      BiddingHand hand, BidOffer opening, List<BidOffer> exploration) {
    var nearby =
        exploration.stream()
            .filter(
                offer ->
                    offer.bid().points() >= opening.bid().points()
                        && offer.bid().points() <= opening.bid().points() + 1)
            .toList();
    if (nearby.isEmpty()) {
      return opening;
    }
    double baseline = expectedScores.expectedDeclarerScore(hand, opening.bid());
    var challenger =
        nearby.stream()
            .map(offer -> Map.entry(offer, expectedScores.expectedDeclarerScore(hand, offer.bid())))
            .filter(entry -> entry.getValue() > baseline)
            .max(Map.Entry.comparingByValue());
    if (challenger.isEmpty()) {
      return opening;
    }
    var offer = challenger.orElseThrow().getKey();
    var base = expectedScores.initialBiddingSamples(hand, opening.bid());
    var trial = expectedScores.initialBiddingSamples(hand, offer.bid());
    // 첫 입찰의 도전은 짝지은 비교에서 이득이 뚜렷해야 채택합니다.
    return trial.mean() > base.mean() && !trial.differenceIsUncertain(base) ? offer : opening;
  }

  private BidOffer bestScoringOffer(
      BiddingHand hand, List<Candidate> contenders, AtomicReference<BiddingAction> fallback) {
    if (contenders.size() == 1) {
      return contenders.get(0).offer();
    }
    // 백런의 손실까지 포함한 평균 정산점으로 상위 두 후보를 찾습니다.
    var finalists =
        contenders.stream()
            .map(
                candidate ->
                    new ScoredCandidate(
                        candidate,
                        expectedScores.initialBiddingSamples(hand, candidate.offer().bid())))
            .sorted(SCORE_ORDER.reversed())
            .limit(2)
            .toList();
    var first = finalists.get(0);
    var second = finalists.get(1);
    // 표본 수가 같은 후보들의 비교만 제한 시간의 대체 선택으로 사용합니다.
    fallback.set(first.offer());
    if (!first.samples().differenceIsUncertain(second.samples())) {
      return first.offer();
    }
    // 첫 표본의 오차 안에 평균 차이가 있으면 같은 배분을 더 돌려 누적 평균을 비교합니다.
    return finalists.stream()
        .map(
            finalist ->
                new ScoredCandidate(
                    finalist.candidate(),
                    expectedScores.expandedBiddingSamples(hand, finalist.offer().bid())))
        .max(SCORE_ORDER)
        .orElseThrow()
        .offer();
  }

  private static void logCandidates(java.util.Collection<BidOffer> offers) {
    AuctionDiagnostics.offered(offers);
    java.util.logging.Logger.getLogger("mighty.ai.contract").fine(
        () -> "AUCTION offers=" + offers);
  }

  private static Stream<Candidate> candidates(BidAssessment assessment, List<BidOffer> legal) {
    var first = candidate(assessment, legal);
    // 곱노를 도전 후보로 표시한 엿노 패에 한해, 같은 문양 안에서도 두 공약의 손익을 비교합니다.
    if (assessment.trump() == Trump.NO_TRUMP
        && assessment.compareWithSuitedBids()
        && assessment.openingPoints() == 16
        && assessment.ceilingPoints() == 17
        && first.filter(candidate -> candidate.offer().bid().points() == 16).isPresent()) {
      var challenge = new BidOffer(new Bid(17, Trump.NO_TRUMP));
      if (legal.contains(challenge)) {
        return Stream.concat(first.stream(), Stream.of(new Candidate(challenge, assessment)));
      }
    }
    return first.stream();
  }

  private static Optional<Candidate> candidate(BidAssessment assessment, List<BidOffer> legal) {
    return legal.stream()
        .filter(offer -> offer.bid().trump() == assessment.trump())
        .filter(
            offer ->
                offer.bid().points() >= assessment.openingPoints()
                    && offer.bid().points() <= assessment.ceilingPoints())
        .min(Comparator.comparingInt(offer -> offer.bid().points()))
        .map(offer -> new Candidate(offer, assessment));
  }
}
