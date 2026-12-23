package mighty.ai.preparation;
import mighty.ai.planning.RecoverySequence;

import static mighty.ai.preparation.PreparationDeclarations.declarationSequence;
import static mighty.ai.preparation.PreparationDeclarations.highRoute;

import java.util.*;
import mighty.ai.bidding.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.planning.BidderSupportPlan;
import mighty.ai.planning.HighNoTrumpPlan;
import mighty.ai.planning.NoTrumpOpeningPlanner;
import mighty.ai.planning.NoTrumpPlanner;
import mighty.ai.planning.NoTrumpSoloPlan;
import mighty.ai.planning.distribution.NoTrumpDistribution;
import mighty.ai.planning.distribution.NoTrumpDistributionEvaluator;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.friend.CardFriend;
import mighty.game.friend.FriendSelection;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.*;
import mighty.game.rule.Rules;
import mighty.model.*;

/**
 * 합법 공약별로 남길 패를 탐색하고, 실제 지불할 공약 안에서만 변경을 제안합니다.
 */
public final class PreparationPlanner {
  public static final String FRIEND_ENTRY_PLANNING = FriendEntryPlanning.OPTION;
  public static final String JOINT_CONTRACT_PLANNING = JointContractPlanning.OPTION;

  private static final Bid FIFTEEN_NO_TRUMP = new Bid(15, Trump.NO_TRUMP);
  private static final Bid FULL_NO_TRUMP = new Bid(Bid.MAX_POINTS, Trump.NO_TRUMP);

  private final RuleFriendPolicy friend = new RuleFriendPolicy();
  private final BiddingHandEvaluator bids = new BiddingHandEvaluator();
  private final BidExpectedScoreEvaluator expectedScores = new BidExpectedScoreEvaluator();
  private final PreparedRoundEvaluator preparedScores;

  public PreparationPlanner() {
    this(new PreparedRoundEvaluator());
  }

  PreparationPlanner(PreparedRoundEvaluator preparedScores) {
    this.preparedScores = Objects.requireNonNull(preparedScores);
  }

  /**
   * 낙찰 뒤에는 공개 입찰을 반영하되 바닥을 받기 전까지 열 장만 사용합니다.
   */
  public Bid beforeKittyContract(List<Card> hand, Bid awarded, Bid current) {
    return beforeKittyContract(hand, awarded, current, new Seat(0), List.of());
  }

  public Bid beforeKittyContract(
      List<Card> hand, Bid awarded, Bid current, Seat self, List<PublicBid> auction) {
    var cards = BiddingHand.from(hand);
    var candidates = new LinkedHashSet<Bid>();
    candidates.add(current);
    var assessments = bids.assess(cards);
    for (var assessment : assessments) {
      firstChange(awarded, current, GamePhase.BEFORE_KITTY, assessment)
          .ifPresent(candidates::add);
    }
    var planned = beforePublicBid(cards, awarded, current, self, auction)
        .filter(
            bid -> ContractChangeRules.canChange(awarded, current, bid, GamePhase.BEFORE_KITTY));
    planned.ifPresent(candidates::add);
    var revisedRoute = mighty.ai.bidding.NoTrumpRebidRevised.beforeKitty(hand, awarded, current, self, auction,
        DiscardCandidateComparison.relativeAuction(self, auction));
    if (revisedRoute.isPresent()) return revisedRoute.orElseThrow();
    var rebidRoute = NoTrumpRebidPaths.beforeKitty(hand, awarded, current, self, auction,
        DiscardCandidateComparison.relativeAuction(self, auction), planned);
    if (rebidRoute.isPresent()) return rebidRoute.orElseThrow();
    java.util.logging.Logger.getLogger("mighty.ai.contract").fine(
        () -> "BEFORE_KITTY candidates=" + candidates);
    boolean fifteenNoTrump = FIFTEEN_NO_TRUMP.equals(awarded) && FIFTEEN_NO_TRUMP.equals(current);
    boolean supportedNoTrump = fifteenNoTrump
        && assessments.stream().anyMatch(assessment -> supports(assessment, current));
    // 복원 신호가 있어도 닷노 자체가 수행 가능하면 현재 공약도 함께 비교합니다.
    if (!supportedNoTrump && planned.isPresent()) {
      return planned.orElseThrow();
    }
    if (fifteenNoTrump && !supportedNoTrump && candidates.size() == 2) {
      return candidates.stream().filter(bid -> !bid.equals(current)).findFirst().orElseThrow();
    }
    if (candidates.size() == 1) {
      return current;
    }
    var relative = DiscardCandidateComparison.relativeAuction(self, auction);
    Bid best = current;
    double bestScore = Double.NEGATIVE_INFINITY;
    for (Bid candidate : candidates) {
      double score = expectedScores.expectedConfirmedScore(cards, candidate, relative);
      if (score > bestScore) {
        best = candidate;
        bestScore = score;
      }
    }
    return best;
  }

  private static Optional<Bid> firstChange(
      Bid awarded, Bid current, GamePhase phase, BidAssessment assessment) {
    if (!assessment.canCompete()) {
      return Optional.empty();
    }
    for (int points = Math.max(assessment.openingPoints(), current.points());
        points <= assessment.ceilingPoints(); points++) {
      var bid = new Bid(points, assessment.trump());
      if (!bid.equals(current) && ContractChangeRules.canChange(awarded, current, bid, phase)) {
        return Optional.of(bid);
      }
    }
    return Optional.empty();
  }

  /** 비딩 표본에서 두 특수 카드를 직접 보유한 경우에만 현재 노기루 독박을 추가 비교합니다. */
  public PreparationPlan chooseSampled(DiscardView view, List<Bid> history) {
    return chooseSampled(view, history, false);
  }

  /** Exact-contract preparation for the isolated hypothetical award; live planning is unchanged. */
  public PreparationPlan chooseSampledKeeping(DiscardView view) {
    var contract = view.contract();
    var explorer = new DiscardPlanExplorer();
    var candidates = explorer.sampledCandidates(view, contract).stream()
        .filter(c -> c.plan().contract().equals(contract) && c.plan().publicReturn().isEmpty()).toList();
    if (candidates.isEmpty()) {
      candidates = explorer.candidatesForContract(view, contract, contract).stream()
          .filter(c -> c.plan().publicReturn().isEmpty()).toList();
    }
    if (candidates.isEmpty()
        && NoTrumpJokerOpening.requiresWinner(contract, new CardFriend(Joker.INSTANCE))) {
      return DiscardPlanExplorer.emergencyKeeping(view);
    }
    if (candidates.isEmpty()) throw new IllegalStateException("No exact plan for " + contract);
    var baseline = PromotionFriendComparison.refineSampled(view, explorer.sampled(view, candidates));
    var finalists = new ArrayList<PreparationPlan>();
    finalists.add(baseline);
    addFriendRecoveryFinalists(view, candidates, finalists);
    return finalists.size() == 1 ? baseline : preparedScores.compareSampledFinalists(
        List.of(contract), view.hand(), finalists, Optional.empty(),
        DiscardCandidateComparison.relativeAuction(view.self(), view.auction()), false);
  }

  /** More expensive contract comparisons, reserved for confirmed scoring. */
  public PreparationPlan chooseSampledConfirmed(DiscardView view, List<Bid> history) {
    return chooseSampled(view, history, true);
  }

  private PreparationPlan chooseSampled(DiscardView view, List<Bid> history, boolean compareContracts) {
    var current = view.contract();
    var awarded = history.isEmpty() ? current : history.get(0);
    boolean canCompareSolo = current.trump() == Trump.NO_TRUMP
        && view.hand().contains(Rules.mighty(Trump.NO_TRUMP)) && view.hand().contains(Joker.INSTANCE);
    if (current.points() == Bid.MAX_POINTS || !compareContracts && !canCompareSolo)
      return sampledWithSharedOpening(view, awarded);
    var explorer = new DiscardPlanExplorer();
    var options = explorer.sampledCandidates(view, awarded);
    var sideResolutions = compareContracts ? sideResolutionRepresentatives(view,options) : List.<PreparationPlan>of();
    var ordinaryOptions = sideResolutions.isEmpty() ? options : options.stream()
        .filter(c->c.purpose().route()!=DiscardPlanExplorer.Route.MIGHTY_SIDE_RESOLUTION).toList();
    if (ordinaryOptions.isEmpty()) ordinaryOptions=options;
    var baseline = PromotionFriendComparison.refineSampled(view, explorer.sampled(view, ordinaryOptions));
    var finalists = new ArrayList<PreparationPlan>();
    finalists.add(baseline);
    addFriendRecoveryFinalists(view, options, finalists);
    int friendScreenEnd = finalists.size();
    var order = DiscardPlanExplorer.preference(view);
    if (compareContracts && baseline.contract().equals(current)
        && current.trump() == Trump.NO_TRUMP
        && Boolean.getBoolean(mighty.ai.evaluation.NoTrumpRebidRisk.ORDINARY_RAISE_OPTION)) {
      ordinaryOptions.stream()
          .filter(c -> c.plan().contract().trump() == Trump.NO_TRUMP
              && c.plan().contract().points() > current.points()
              && c.plan().contract().points() < Bid.MAX_POINTS
              && c.plan().publicReturn().isEmpty())
          .min(order).map(PreparationPlanner::executablePlan)
          .filter(p -> NoTrumpJokerOpening.permits(p, retained(view.hand(), p.discarded())))
          .map(p -> PromotionFriendComparison.refineSampled(view, p))
          .ifPresent(finalists::add);
    }
    if (canCompareSolo && baseline.friend() != SpecialFriend.NONE) {
      // The known controls may make a one-concession solo profitable despite its structural rank.
      options.stream().filter(c -> c.plan().contract().equals(current)
          && c.plan().friend() == SpecialFriend.NONE
          && (c.purpose().route() == DiscardPlanExplorer.Route.CONCEDE
              || c.purpose().route() == DiscardPlanExplorer.Route.RUN))
          .min(order).map(DiscardPlanExplorer.Candidate::plan)
          .map(plan -> PromotionFriendComparison.refineSampled(view, plan))
          .ifPresent(finalists::add);
    }
    Optional<PreparationPlan> alternateDenomination = Optional.empty();
    if (compareContracts && baseline.contract().points() < Bid.MAX_POINTS) {
      alternateDenomination = midrangeAlternative(view, awarded, explorer, ordinaryOptions, baseline)
          // A short friend screen does not replace the independent denomination proof.
          .filter(plan -> !finalists.contains(plan)
              || (mighty.ai.PersonalStrategyDefaults.enabled("mighty.experimental.preserveDenominationProof")
                  && mighty.ai.PersonalStrategyDefaults.enabled(NoTrumpNamedAceAlternatives.OPTION)
                  && !plan.equals(baseline) && finalists.subList(1, friendScreenEnd).contains(plan)
                  && plan.contract().equals(current)
                  && current.trump() == Trump.NO_TRUMP));
      // Only trial admitted, executable plans: one suited and one no-trump full bid.
      // A tied structural loss estimate admits comparison; it does not imply a sweep.
      for (boolean noTrump : new boolean[] {false, true}) {
        var full = options.stream()
            .filter(c -> c.plan().contract().points() == Bid.MAX_POINTS
                && (c.plan().contract().trump() == Trump.NO_TRUMP) == noTrump)
            .filter(c -> c.plan().publicReturn().isEmpty())
            .filter(c -> !mighty.ai.evaluation.NoTrumpRebidRisk.requiresFastFallback(
                current, view.hand(), c.plan()))
            .min(order).map(PreparationPlanner::executablePlan);
        full.filter(plan -> NoTrumpJokerOpening.permits(plan, retained(view.hand(), plan.discarded())))
            .map(plan -> PromotionFriendComparison.refineSampled(view, plan))
            .ifPresent(finalists::add);
      }
    }
    if (compareContracts) {
      options.stream().filter(c -> c.plan().publicReturn().isPresent()).min(order)
          .map(PreparationPlanner::executablePlan).ifPresent(finalists::add);
    }
    // Compare the legal levels of this distinct operating plan, not just
    // the structurally lowest opposite-denomination contract. Keep the
    // ordinary alternative in the same paired screen.
    if (!sideResolutions.isEmpty()) {
      alternateDenomination.filter(p->!finalists.contains(p)).ifPresent(finalists::add);
      sideResolutions.stream().filter(p->!finalists.contains(p)).forEach(finalists::add);
    }
    if (finalists.size() == 1 && alternateDenomination.isEmpty()) return baseline;
    return preparedScores.compareSampledFinalists(history.isEmpty() ? List.of(current) : history,
        view.hand(), finalists, alternateDenomination,
        DiscardCandidateComparison.relativeAuction(view.self(), view.auction()), compareContracts);
  }

  private static List<PreparationPlan> sideResolutionRepresentatives(DiscardView view,
      List<DiscardPlanExplorer.Candidate> candidates) {
    var order=DiscardPlanExplorer.preference(view);
    var byContract=new TreeMap<Integer,DiscardPlanExplorer.Candidate>();
    for(var c:candidates) {
      if(c.purpose().route()!=DiscardPlanExplorer.Route.MIGHTY_SIDE_RESOLUTION) continue;
      byContract.merge(c.plan().contract().points(),c,(a,b)->order.compare(a,b)<=0?a:b);
    }
    // All legal midrange levels of one representative route. The usual
    // normal evaluation retains the existing operational alternatives.
    return byContract.values().stream().map(PreparationPlanner::executablePlan).toList();
  }

  private static void addFriendRecoveryFinalists(DiscardView view, List<DiscardPlanExplorer.Candidate> options,
      List<PreparationPlan> finalists) {
    options.stream().filter(NoTrumpFriendRecovery::isCandidate)
        .map(DiscardPlanExplorer.Candidate::plan)
        .filter(p -> !finalists.contains(p)).forEach(finalists::add);
    NoTrumpNamedAceAlternatives.comparisonPlans(view, options).stream()
        .filter(p -> !finalists.contains(p)).forEach(finalists::add);
  }

  static Optional<PreparationPlan> midrangeAlternative(DiscardView view, Bid awarded,
      DiscardPlanExplorer explorer, List<DiscardPlanExplorer.Candidate> options, PreparationPlan baseline) {
    var order = DiscardPlanExplorer.preference(view);
    var candidate = options.stream().filter(c -> c.plan().contract().points() < Bid.MAX_POINTS
        && (c.plan().contract().trump() == Trump.NO_TRUMP) != (baseline.contract().trump() == Trump.NO_TRUMP))
        .filter(c -> !mighty.ai.evaluation.NoTrumpRebidRisk.requiresFastFallback(
            view.contract(), view.hand(), c.plan()))
        .min(order).orElse(null);
    if (candidate == null) return Optional.empty();

    var contract = candidate.plan().contract();
    if (contract.trump() != Trump.NO_TRUMP && candidate.plan().friend() == SpecialFriend.NONE) {
      // The few fast burials may leave only a weak solo. Search normal burials
      // for this one contract, not for every denomination or level.
      var solo = candidate;
      candidate = explorer.candidatesForContract(view, awarded, contract).stream()
          .filter(c -> c.plan().friend() != SpecialFriend.NONE)
          .min(order).filter(c -> c.estimatedLosses() < solo.estimatedLosses())
          .orElse(candidate);
    } else if (contract.trump() == Trump.NO_TRUMP && candidate.purpose().route() == DiscardPlanExplorer.Route.CALL_TOP) {
      var direct = candidate;
      // Keep the same named friend and call, but cash an off-suit ace first
      // when an otherwise equivalent ready-made entry exists.
      candidate = options.stream().filter(c -> c.plan().contract().equals(contract)
          && c.purpose().route() == DiscardPlanExplorer.Route.SIDE_ENTRY
          && c.estimatedLosses() <= direct.estimatedLosses()
          && c.plan().friend().equals(direct.plan().friend())
          && c.plan().discarded().equals(direct.plan().discarded())
          && c.plan().secondLead().equals(direct.plan().openingLead())
          && c.plan().openingLead().filter(card -> card.rank() == Rank.ACE
              && !card.equals(Rules.mighty(Trump.NO_TRUMP))
              && card.suit() != c.purpose().primary()).isPresent())
          .min(order).orElse(direct);
    }
    return Optional.of(PromotionFriendComparison.refineSampled(view, executablePlan(candidate)));
  }

  private static PreparationPlan sampledWithSharedOpening(DiscardView view, Bid awarded) {
    var plan = new DiscardPlanExplorer().sampled(view, awarded);
    // Fast bidding retains the same opening candidates, with only the bounded
    // D19 comparison rather than the complete live paired confirmation.
    return PromotionFriendComparison.refineSampled(view, plan);
  }

  public PreparationPlan choose(DiscardView view) {
    return choose(view, view.contract());
  }

  /**
   * 최초 낙찰이 풀인지 여부도 보존하여 준비 중 인상을 풀 낙찰과 혼동하지 않습니다.
   */
  public PreparationPlan choose(DiscardView view, Bid awarded) {
    return choose(view, awarded, List.of(awarded, view.contract()));
  }

  public PreparationPlan choose(DiscardView view, Bid awarded, List<Bid> history) {
    var frame = mighty.game.round.ChipEvaluation.current();
    // 가상 배분 안에서는 다시 대국을 펼치지 않고 같은 운영 후보의 대표안을 쓴다.
    if (frame != null && (!frame.numbering().isEmpty() || !frame.declarer().equals(view.self()))) {
      return sampledWithSharedOpening(view, awarded);
    }
    var current = view.contract();
    var trace = java.util.logging.Logger.getLogger("mighty.ai.contract");
    long generationStart = trace.isLoggable(java.util.logging.Level.FINE) && Boolean.getBoolean(JOINT_CONTRACT_PLANNING)
        ? System.nanoTime() : 0L;
    boolean jointEnabled=Boolean.getBoolean(JOINT_CONTRACT_PLANNING) && view.mode()==GameMode.FIVE_PLAYER
        && frame!=null && frame.table().active().size()==5 && frame.table().balances().size()==5;
    var extra = new ArrayList<DiscardPlanExplorer.Candidate>();
    var explorer = new DiscardPlanExplorer();
    var candidates = jointEnabled && Boolean.getBoolean(OperationalBurialAlternatives.OPTION)
        ? explorer.exploreWithBurials(view,awarded,extra) : explorer.explore(view,awarded);
    long generationDone=generationStart!=0?System.nanoTime():0L;
    if (trace.isLoggable(java.util.logging.Level.FINE)) {
      candidates.forEach(c -> trace.fine(c::describe));
    }
    var sideResolutions = jointEnabled ? List.<PreparationPlan>of() : sideResolutionRepresentatives(view,candidates);
    var ordinary = sideResolutions.isEmpty() ? candidates : candidates.stream()
        .filter(c->c.purpose().route()!=DiscardPlanExplorer.Route.MIGHTY_SIDE_RESOLUTION).toList();
    if(ordinary.isEmpty()) ordinary=candidates;
    var ranked = ordinary.stream()
        .sorted(Comparator.comparing((DiscardPlanExplorer.Candidate c) -> NoTrumpFriendRecovery.isCandidate(c) || NoTrumpNamedAceAlternatives.isCandidate(c))
            .thenComparing((DiscardPlanExplorer.Candidate c) -> c.plan().publicReturn().isPresent())
            .thenComparing(c -> !c.plan().contract().equals(current))
            .thenComparing(DiscardPlanExplorer.preference(view)))
        .map(PreparationPlanner::executablePlan)
        .filter(p -> NoTrumpJokerOpening.permits(p, retained(view.hand(), p.discarded())))
        .toList();
    final List<PreparationPlan> plans;
    var entry = retainedEntry(view, history.isEmpty() ? List.of(awarded, current) : history);
    if (entry.isPresent()) {
      // 비교를 마치지 못해도 호출 카드와 승격 자원을 함께 남긴다.
      var named = entry.get();
      var combined = new ArrayList<PreparationPlan>();
      combined.add(named);
      for (var alternative : ranked) {
        if (!alternative.equals(named)) combined.add(alternative);
      }
      plans = List.copyOf(combined);
    } else plans = ranked.isEmpty() ? List.of(DiscardPlanExplorer.emergencyKeeping(view)) : ranked;
    if (current.trump() == Trump.NO_TRUMP && plans.size() == 1
        && plans.get(0).contract().equals(current)
        && qualifyNoTrump(view.hand(), plans.get(0)).isEmpty()) {
      trace.warning("FINAL_NO_TRUMP_FORCED_NO_LEGAL_ALTERNATIVE current=" + current);
    }
    trace.fine(() -> "AFTER_KITTY current=" + current + " denominations="
        + plans.stream().map(p -> p.contract().trump()).distinct().sorted().toList());
    trace.fine(() -> "DISCARD rankings=" + plans.stream().map(PreparationPlan::contract).toList());
    var declarations = history.isEmpty() ? List.of(awarded, current) : history;
    var relativeAuction = DiscardCandidateComparison.relativeAuction(view.self(), view.auction());
    if (jointEnabled) {
      var burialPair=extra.stream().map(PreparationPlanner::executablePlan).toList();
      trace.fine(() -> "E04 burialPair="+burialPair);
      var representatives = JointContractPlanning.representatives(view, declarations, plans,burialPair);
      if (generationStart != 0) {
        long shortlistDone=System.nanoTime();
        trace.fine(() -> "E03 generationNs=" +(shortlistDone-generationStart));
        trace.fine(() -> "E04 stages exploreNs="+(generationDone-generationStart)
            +" structuralShortlistNs="+(shortlistDone-generationDone));
      }
      trace.fine(() -> "E02 shortlisted=" + representatives.size() + "/" + plans.size()
          + " plans=" + representatives);
      return preparedScores.chooseJointDiscard(declarations, view.hand(), plans, representatives, relativeAuction,
          plan -> withOptionalNoTrumpPlans(view, declarations, PromotionFriendComparison.refine(view, plan,
              declarations.stream().distinct().count() == 1), false)).plan();
    }
    var selected = preparedScores.chooseDiscard(declarations, view.hand(), plans, relativeAuction);
    var refined = PromotionFriendComparison.refine(view, selected,
        declarations.stream().distinct().count() == 1);
    trace.fine(() -> "FINAL_PREPARATION " + refined);
    var priced = withOptionalNoTrumpPlans(view, declarations, refined, false);
    var finalPlan=preparedScores.compareMightySideResolution(declarations,view.hand(),priced,sideResolutions,relativeAuction);
    if (!sideResolutions.isEmpty()) trace.fine(() -> "FINAL_SIDE_RESOLUTION baseline="+priced+" selected="+finalPlan);
    return finalPlan;
  }

  public PreparationPlan withOptionalNoTrumpPlans(DiscardView view, List<Bid> history,
      PreparationPlan base, boolean quick) {
    var contextual = withMidToss(view, history, base, quick);
    var selected = NoTrumpJokerOpening.finish(contextual,
        retained(view.hand(), contextual.discarded()));
    boolean namedAce = Boolean.getBoolean(FRIEND_ENTRY_PLANNING);
    boolean deficitHonor = Boolean.getBoolean(DeficitHonorFriend.OPTION);
    if (history.isEmpty()) return selected;
    boolean pairedHonor = !namedAce && !deficitHonor
        && mighty.ai.PersonalStrategyDefaults.enabled(mighty.ai.PersonalStrategyDefaults.D13_R)
        && selected.friend() == mighty.game.friend.SpecialFriend.FIRST_TRICK
        && selected.contract().trump() == mighty.model.Trump.NO_TRUMP
        && (selected.contract().points() == 16 || selected.contract().points() == 17)
        && view.contract().points() == 16
        && view.contract().trump() == mighty.model.Trump.NO_TRUMP;
    if (!namedAce && !deficitHonor && !pairedHonor) return selected;
    var frame = mighty.game.round.ChipEvaluation.current();
    if (frame != null && (frame.table().active().size() != 5
        || !frame.numbering().isEmpty() || !frame.declarer().equals(view.self()))) return selected;
    if (selected.requestsMidToss() || selected.requestsNoTrumpSupportTrial()) return selected;
    var entries = new ArrayList<PreparationPlan>();
    if (namedAce) entries.addAll(FriendEntryPlanning.candidates(view, history, selected));
    var deficitEntries = (deficitHonor || pairedHonor) ? DeficitHonorFriend.candidates(view, selected)
        .stream().filter(p -> qualifyNoTrump(view.hand(), p).isPresent()).toList()
        : List.<PreparationPlan>of();
    entries.addAll(deficitEntries);
    var trace = java.util.logging.Logger.getLogger("mighty.ai.contract");
    trace.fine(() -> "D06 candidates=" + (entries.size()-deficitEntries.size())
        + " contract=" + selected.contract()
        + " quick=" + quick);
    if (deficitHonor) trace.fine(() -> "D13 candidates=" + deficitEntries);
    if (pairedHonor) {
      var challenger = deficitEntries.stream().filter(p -> p.contract().equals(view.contract())).findFirst();
      if (challenger.isEmpty()) return selected;
      return preparedScores.compareRetainedHonor(history, view.hand(),
          DiscardCandidateComparison.relativeAuction(view.self(), view.auction()), selected,
          challenger.get(), quick);
    }
    var compared = preparedScores.compareFriendEntries(history, view.hand(),
        DiscardCandidateComparison.relativeAuction(view.self(), view.auction()), selected, entries, quick);
    if (deficitHonor && !deficitEntries.isEmpty()) trace.fine(() -> "D13 selected="
        + DeficitHonorFriend.REASON.equals(compared.reason()) + " plan=" + compared);
    return NoTrumpJokerOpening.finish(compared, retained(view.hand(), compared.discarded()));
  }

  /** Same public plan selection in live preparation and the hypothetical award. */
  public PreparationPlan withMidToss(DiscardView view, List<Bid> history, PreparationPlan base, boolean quick) {
    if (!NoTrumpMidToss.isEnabled() || !base.contract().equals(view.contract())
        || base.publicReturn().isPresent() || base.requestsNoTrumpSupportTrial()) return base;
    var frame = mighty.game.round.ChipEvaluation.current();
    if (frame != null && !frame.numbering().isEmpty()) return base;
    return NoTrumpMidToss.candidate(view).map(plan -> preparedScores.compareMidToss(history,
        view.hand(), DiscardCandidateComparison.relativeAuction(view.self(), view.auction()),
        base, plan, quick)).orElse(base);
  }

  private static Optional<PreparationPlan> retainedEntry(DiscardView view, List<Bid> history) {
    var nt = Trump.NO_TRUMP;
    var contract = view.contract();
    if (contract.trump() != nt || contract.points() < 17 || contract.points() == Bid.MAX_POINTS
        || !view.hand().contains(Rules.mighty(nt)) || view.auction().isEmpty()) return Optional.empty();
    // 두 특수 카드가 있으면 입찰자의 문양으로, 조커가 밖이면 콜과 승격을 함께 보존한다.
    boolean joker = view.hand().contains(Joker.INSTANCE);
    var gun = Rules.gun(nt);
    if (!joker && !view.hand().contains(gun)) return Optional.empty();
    var hand = BiddingHand.from(view.hand());
    var buried = new ArrayList<Card>();
    for (var c : view.hand()) {
      if (!(c instanceof StandardCard card) || card.points() > 0 || card.equals(gun)
          || card.equals(Rules.mighty(nt))) continue;
      var suit = card.suit();
      if (joker ? hand.ordinaryTopRunLength(suit, nt) == 0
          : suit == gun.suit() || hand.ordinaryTopRunLength(suit, nt) > 0
              && hand.ordinaryHolding(suit, nt).size() <= 3) buried.add(c);
    }
    if (buried.size() != 3) return Optional.empty();
    var kept = retained(view.hand(), buried);
    var own = BiddingHand.from(kept);
    var fv = new FriendView(view.self(), contract, kept, buried, history, view.auction());
    if (joker) {
      var target = RuleFriendPolicy.bidderEntry(fv, own);
      if (target.isEmpty()) return Optional.empty();
      var suit = ((StandardCard) target.get().card()).suit();
      var first = Arrays.stream(Suit.values()).filter(s -> s != suit && own.ordinaryTopRunLength(s, nt) >= 2)
          .map(s -> new StandardCard(s, Rank.ACE)).filter(c -> !c.equals(Rules.mighty(nt))).findFirst();
      if (first.isPresent()) return Optional.of(new PreparationPlan(contract, buried, target.get(),
          "입찰자 K 진입과 독립 승구 보존", first));
    } else if (own.holding(gun.suit()).size() >= 2
        && new RuleFriendPolicy().choose(fv) instanceof CardFriend named
        && named.card() instanceof StandardCard target && target.suit() == gun.suit()
        && !view.hand().contains(target) && own.holding(target.suit()).ranks().stream()
            .anyMatch(r -> r.value() == target.rank().value() - 1)) {
      return Optional.of(new PreparationPlan(contract, buried, named, "조커콜과 승격 카드 보존",
          Optional.of(gun)));
    }
    return Optional.empty();
  }

  private static PreparationPlan executablePlan(DiscardPlanExplorer.Candidate candidate) {
    var plan = candidate.plan();
    if (plan.contract().trump() == Trump.NO_TRUMP && plan.contract().points() == Bid.MAX_POINTS
        && plan.friend().equals(new CardFriend(Joker.INSTANCE)) && !candidate.secondCallsJoker()) {
      for (var line : candidate.lines()) {
        if (line.size() >= 6 && line.tops() >= 4 && line.hasWater()
            && plan.openingLead().filter(c -> c.suit() != line.suit()).isPresent()) {
          return new PreparationPlan(plan.contract(), plan.discarded(), plan.friend(),
              "긴 주력의 연속 승구를 먼저 전개", Optional.of(line.high()));
        }
      }
    }
    // 풀노에서 주력 과반과 연속 탑을 확보하면 먼저 주력 분포를 확인한다.
    // 유일한 사이드 진입과 회수 탑은 조커프를 찾을 때까지 함께 남긴다.
    if (plan.contract().trump() == Trump.NO_TRUMP && plan.contract().points() == Bid.MAX_POINTS
        && plan.friend().equals(new CardFriend(Joker.INSTANCE))
        && !plan.discarded().contains(Rules.mighty(Trump.NO_TRUMP))
        && plan.publicReturn().isEmpty()) {
      var main = candidate.lines().get(candidate.purpose().primary().ordinal());
      var sides = candidate.lines().stream().filter(l -> l != main && l.size() > 0).toList();
      if (main.size() > main.outside().size() && main.tops() > main.loose()
          && sides.size() == 1 && sides.get(0).loose() > 0 && sides.get(0).tops() > 0
          && plan.openingLead().filter(c -> c.suit() == sides.get(0).suit()).isPresent()) {
        return new PreparationPlan(plan.contract(), plan.discarded(), plan.friend(), plan.reason(),
            Optional.of(main.high()));
      }
    }
    // 승격이나 반환을 계획하지 못한 기루라면 임의의 최저 카드를 초구로 고정하지 않는다.
    if (candidate.purpose().route() == DiscardPlanExplorer.Route.HANDOFF
        && plan.contract().trump() != Trump.NO_TRUMP) {
      return new PreparationPlan(plan.contract(), plan.discarded(), plan.friend(), plan.reason());
    }
    return plan;
  }

  private static Optional<PreparationPlan> qualifyNoTrump(
      List<Card> seen, PreparationPlan candidate) {
    var qualified = qualifyNoTrumpCore(seen, candidate);
    return qualified.map(plan -> NoTrumpJokerOpening.finish(plan, retained(seen, plan.discarded())));
  }

  private static Optional<PreparationPlan> qualifyNoTrumpCore(
      List<Card> seen, PreparationPlan candidate) {
    if (candidate.contract().trump() != Trump.NO_TRUMP) {
      return Optional.of(candidate);
    }
    var kept = retained(seen, candidate.discarded());
    if (candidate.friend().equals(new CardFriend(Joker.INSTANCE))) {
      var draw = mighty.ai.planning.MightyDrawPlan.find(kept, candidate.discarded())
          .filter(path -> path.allows(candidate.contract()));
      if (draw.isPresent()) {
        return Optional.of(new PreparationPlan(candidate.contract(),
            candidate.discarded(), candidate.friend(), candidate.reason(),
            Optional.of(draw.get().leads().get(0))));
      }
    }
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    var joker = Joker.INSTANCE;
    if (!kept.contains(mighty) && !candidate.discarded().contains(mighty)
        && candidate.friend().equals(new CardFriend(mighty))) {
      var opening = RecoverySequence.mightyFriendOpening(kept, candidate.discarded());
      if (opening.isPresent()) {
        return Optional.of(new PreparationPlan(candidate.contract(), candidate.discarded(),
            candidate.friend(), candidate.reason(), opening, Optional.of(Rules.gun(Trump.NO_TRUMP))));
      }
    }
    if (kept.contains(mighty) && kept.contains(joker)) {
      return Optional.of(candidate);
    }
    if (kept.contains(mighty) && !candidate.discarded().contains(joker)) {
      if (candidate.friend().equals(new CardFriend(joker))) {
        return Optional.of(candidate);
      }
      var gun = Rules.gun(Trump.NO_TRUMP);
      // 초구 조커는 무효이고, 노기루에서 자기 마이티를 제외한 일반 A는 간을 맞지 않습니다.
      var opener = RecoverySequence.callOpening(kept,
          candidate.discarded(), Trump.NO_TRUMP);
      if (kept.contains(gun) && opener.isPresent()) {
        return Optional.of(new PreparationPlan(candidate.contract(), candidate.discarded(),
            candidate.friend(), "초구 일반 A로 선을 확보하고 2구에 조커콜을 실행합니다.",
            opener, Optional.of(gun)));
      }
      if (NoTrumpJokerOpening.requiresWinner(candidate.contract(), new CardFriend(joker))) {
        return Optional.of(candidate);
      }
      return Optional.of(plan(candidate.contract(), candidate.discarded(), new CardFriend(joker)));
    }
    if (kept.contains(joker) && !candidate.discarded().contains(mighty)) {
      return Optional.of(candidate.friend().equals(new CardFriend(mighty)) ? candidate
          : plan(candidate.contract(), candidate.discarded(), new CardFriend(mighty)));
    }
    return Optional.empty();
  }

  private Optional<PreparationPlan> qualified(
      List<Card> seen, PreparationPlan candidate) {
    var qualifying = qualifyNoTrump(seen, candidate);
    if (qualifying.isEmpty()) {
      java.util.logging.Logger.getLogger("mighty.ai.contract").fine(
          () -> "FINAL_NO_TRUMP_INELIGIBLE candidate=" + candidate.contract());
    }
    return qualifying;
  }

  private PreparationPlan suitedFallback(
      ContractContext context, List<Card> seen, List<Card> buried,
      java.util.function.Supplier<PreparationPlan> unqualified) {
    var hand = BiddingHand.from(seen);
    for (Trump trump : Arrays.stream(Trump.values()).filter(t -> t != Trump.NO_TRUMP)
        .sorted(Comparator.comparingInt(hand::trumpCount).reversed()).toList()) {
      for (int points = context.current().points(); points <= Bid.MAX_POINTS; points++) {
        var bid = new Bid(points, trump);
        if (!ContractChangeRules.canChange(context.awarded(), context.current(), bid,
            context.phase())) {
          continue;
        }
        return prepare(context, evaluate(retained(seen, buried), buried, EnumSet.of(trump)), bid);
      }
    }
    java.util.logging.Logger.getLogger("mighty.ai.contract").warning(
        () -> "FINAL_NO_TRUMP_FORCED_NO_LEGAL_ALTERNATIVE current=" + context.current());
    return unqualified.get();
  }

  private static void appendDeclarations(List<Bid> history, List<Bid> declarations) {
    // RoundState.reviseContract와 같이 현 공약을 다시 선언한 경우 이력에 추가하지 않습니다.
    for (Bid declaration : declarations) {
      if (history.isEmpty() || !history.get(history.size() - 1).equals(declaration)) {
        history.add(declaration);
      }
    }
  }

  private PreparationPlan bestBySettlement(
      ContractContext context, List<Card> seen, PreparationPlan baseline,
      Collection<PreparationPlan> alternatives) {
    var auction = DiscardCandidateComparison.relativeAuction(context.self(), context.auction());
    var best = qualified(seen, baseline).orElse(null);
    var eligible = new LinkedHashSet<PreparationPlan>();
    alternatives.forEach(candidate -> qualified(seen, candidate).ifPresent(eligible::add));
    if (best == null) {
      best = suitedFallback(context, seen, baseline.discarded(), () -> baseline);
      if (best.equals(baseline) && eligible.isEmpty()) {
        return best;
      }
      if (best.equals(baseline)) {
        best = eligible.iterator().next();
      }
    }
    for (var alternative : eligible) {
      if (alternative.equals(best)) {
        continue;
      }
      double gain = preparedScores.compareContracts(context.current(), seen, alternative, best,
          auction);
      var compared = best.contract();
      java.util.logging.Logger.getLogger("mighty.ai.contract").fine(
          () -> "FINAL_SETTLEMENT candidate=" + alternative.contract() + " baseline=" + compared
              + " gain=" + gain);
      if (gain > 0) {
        best = alternative;
      }
    }
    return best;
  }

  /**
   * 버리기 뒤에는 확정된 열 장을 한 번 평가해 공약 후보를 비교합니다.
   */
  public Bid finalContract(FriendView view, Bid awarded) {
    return finalContract(view, awarded, List.of(awarded, view.contract()));
  }

  public Bid finalContract(FriendView view, Bid awarded, List<Bid> history) {
    var soloContract = oneLossSoloContract(awarded, view.contract(), GamePhase.FRIEND);
    if (qualified(view.hand(), plan(soloContract, view.discardedCards(), SpecialFriend.NONE))
        .filter(p -> p.friend() == SpecialFriend.NONE
            && p.secondLead().isEmpty()).isPresent()
        && NoTrumpSoloPlan.find(view.hand(), view.discardedCards(), soloContract).isPresent()) {
      return soloContract;
    }
    var context =
        new ContractContext(
            view.self(), awarded, view.contract(), history, GamePhase.FRIEND, view.auction());
    if (isFifteenNoTrump(context)) {
      List<Card> seen = new ArrayList<>(view.hand());
      seen.addAll(view.discardedCards());
      if (!view.hand().contains(Joker.INSTANCE)
          && !view.hand().contains(Rules.mighty(Trump.NO_TRUMP))) {
        var fallback = plan(view.contract(), view.discardedCards(), friend.choose(view));
        if (qualified(seen, fallback).isPresent()) {
          return view.contract();
        }
        return suitedFallback(context, seen, view.discardedCards(), () -> fallback)
            .contract();
      }
      return compareAfterFifteenNoTrump(context, seen, view.discardedCards()).contract();
    }
    if (FIFTEEN_NO_TRUMP.equals(awarded)
        && context.current().points() == 17
        && context.current().trump() != Trump.NO_TRUMP) {
      return context.current();
    }
    var kept = BiddingHand.from(view.hand());
    var seen = new ArrayList<>(view.hand());
    seen.addAll(view.discardedCards());
    boolean unresolvedDisguise = unresolvedShortFifteen(context, BiddingHand.from(seen));
    var support =
        unresolvedDisguise
            ? Optional.<BidderSupportPlan>empty()
            : BidderSupportPlan.forContract(
                kept, view.self(), view.auction(), view.contract(), view.discardedCards());
    if (view.contract().trump() != Trump.NO_TRUMP && support.isPresent()
        && !view.discardedCards().contains(support.get().called())
        && HighNoTrumpPlan.find(kept).filter(p -> p.canRun(kept)).isEmpty()) {
      return view.contract();
    }
    var route = highRoute(kept, awarded);
    if (route.isPresent()) {
      var selected =
          retainedContract(route.get(), kept, awarded, view.contract(), GamePhase.FRIEND);
      var retainedPlan = prepare(context,
          evaluate(view.hand(), view.discardedCards(), EnumSet.of(selected.trump())), selected);
      if (qualified(view.hand(), retainedPlan).isPresent()
          && (!selected.equals(FULL_NO_TRUMP)
          || view.contract().points() == Bid.MAX_POINTS
          || approvedFullUpgrade(
          context,
          evaluate(view.hand(), view.discardedCards()),
          retainedPlan.friend()))) {
        return selected;
      }
    }
    var hand = evaluate(view.hand(), view.discardedCards());
    var baseline = prepare(context, hand, view.contract());
    var alternatives = hand.assessments().stream()
        .map(assessment -> candidate(context, hand, assessment, unresolvedDisguise))
        .flatMap(Optional::stream)
        .map(candidate -> plan(candidate.bid(), hand.buried(), candidate.friend()))
        .toList();
    return bestBySettlement(context, seen, baseline, alternatives).contract();
  }

  private static Bid oneLossSoloContract(Bid awarded, Bid current, GamePhase phase) {
    // 바닥 뒤 닷노에서만 기존 규칙의 합법적인 곱노 인상을 검토합니다.
    var seventeen = new Bid(17, Trump.NO_TRUMP);
    return current.equals(FIFTEEN_NO_TRUMP)
        && ContractChangeRules.canChange(awarded, current, seventeen, phase)
        ? seventeen
        : current;
  }

  public static Optional<Bid> beforePublicBid(
      BiddingHand hand, Bid awarded, Bid current, Seat self, List<PublicBid> auction) {
    return beforePublicBid(
        hand,
        awarded,
        current,
        self,
        auction,
        EarlyAuctionPlan.beforeKitty(hand, awarded, current));
  }

  public static Optional<Bid> beforePublicBid(
      BiddingHand hand,
      Bid awarded,
      Bid current,
      Seat self,
      List<PublicBid> auction,
      Optional<Bid> restored) {
    if (restored.isPresent()) {
      return restored;
    }
    if (BidderSupportPlan.forContract(hand, self, auction, current).isPresent()) {
      return Optional.of(current);
    }
    return highBeforeKitty(hand, awarded, current);
  }

  public static Optional<Bid> highBeforeKitty(BiddingHand hand, Bid awarded, Bid current) {
    return highRoute(hand, awarded)
        .filter(plan -> plan.competitiveShape(hand) || plan.hasTwoSources(hand))
        .map(
            plan ->
                current.equals(new Bid(17, Trump.NO_TRUMP)) && !plan.mighty() && plan.joker()
                    ? new Bid(18, plan.suited())
                    : current);
  }

  private static Bid retainedContract(
      HighNoTrumpPlan plan, BiddingHand hand, Bid awarded, Bid current, GamePhase phase) {
    if (current.trump() != Trump.NO_TRUMP && current.points() > 16 && current.points() < 20) {
      return current;
    }
    int points = plan.canRun(hand) ? 20 : current.trump() == Trump.NO_TRUMP ? current.points() : 17;
    var proposed = new Bid(points, Trump.NO_TRUMP);
    return ContractChangeRules.canChange(awarded, current, proposed, phase) ? proposed : current;
  }

  private static boolean supports(BidAssessment assessment, Bid bid) {
    return assessment.trump() == bid.trump()
        && assessment.canCompete()
        && assessment.ceilingPoints() >= bid.points();
  }

  private static boolean isFifteenNoTrump(ContractContext context) {
    return FIFTEEN_NO_TRUMP.equals(context.awarded()) && FIFTEEN_NO_TRUMP.equals(context.current());
  }

  private PreparationPlan compareAfterFifteenNoTrump(
      ContractContext context, List<Card> seen, List<Card> buried) {
    var kept = retained(seen, buried);
    var noTrump = evaluate(kept, buried, EnumSet.of(Trump.NO_TRUMP));
    PreparationPlan bestFull = null;
    var assessment = noTrump.assessment(Trump.NO_TRUMP);
    if (supports(assessment, FULL_NO_TRUMP) && assessment.openingPoints() == Bid.MAX_POINTS
        && ContractChangeRules.canChange(
        context.awarded(), context.current(), FULL_NO_TRUMP, context.phase())) {
      var eligible = qualified(seen, prepare(context, noTrump, FULL_NO_TRUMP));
      if (eligible.isPresent()
          && fullUpgradeEvidence(context, noTrump, eligible.get().friend()).isPresent()) {
        bestFull = eligible.get();
        if (!hasLongJokerRoute(bestFull.friend(), kept, buried)) {
          return bestFull;
        }
      }
    }
    var baseline = prepare(context, noTrump, FIFTEEN_NO_TRUMP);
    PreparationPlan best = qualified(seen, baseline)
        .orElseGet(() -> suitedFallback(context, seen, buried, () -> baseline));
    for (Trump trump : Trump.values()) {
      // 닷노로 낙찰받았어도 바닥 이후 곱노가 가능하면 같은 배분에서 비교합니다.
      // 문양 전환만 후보로 만들면 노기루 상향은 평가 전에 탈락합니다.
      var bid = new Bid(17, trump);
      if (!ContractChangeRules.canChange(
          context.awarded(), context.current(), bid, context.phase())) {
        continue;
      }
      var suited = evaluate(kept, buried, EnumSet.of(trump));
      if (!supports(suited.assessment(trump), bid)) {
        continue;
      }
      var eligible = qualified(seen, prepare(context, suited, bid));
      if (eligible.isEmpty()) {
        continue;
      }
      var candidate = eligible.get();
      boolean preferred =
          preparedScores.prefers(
              context.current(),
              seen,
              candidate,
              best,
              DiscardCandidateComparison.relativeAuction(context.self(), context.auction()));
      if (preferred) {
        best = candidate;
      }
    }
    if (bestFull != null
        && preparedScores.prefers(
        context.current(),
        seen,
        bestFull,
        best,
        DiscardCandidateComparison.relativeAuction(context.self(), context.auction()))) {
      return bestFull;
    }
    return best;
  }

  private static boolean hasLongJokerRoute(
      mighty.game.friend.FriendSelection friend, List<Card> kept, List<Card> buried) {
    if (!(friend instanceof mighty.game.friend.CardFriend called)
        || !(called.card() instanceof Joker)) {
      return false;
    }
    var hand = BiddingHand.from(kept);
    return NoTrumpPlanner.jokerLongSuitOpening(hand, buried, NoTrumpPlanner.signallingSuit(hand))
        .isPresent();
  }

  private PreparationPlan prepare(ContractContext context, EvaluatedHand hand, Bid bid) {
    var selection = friend.choose(context.friendView(bid, hand.kept(), hand.buried()));
    if (!bid.equals(context.current())) {
      selection = friend.choose(publishedCandidate(context, hand, bid, selection));
    }
    return plan(bid, hand.buried(), selection);
  }

  private boolean approvedFullUpgrade(
      ContractContext context,
      EvaluatedHand hand,
      mighty.game.friend.FriendSelection proposedFriend) {
    return context.current().points() == Bid.MAX_POINTS
        || fullUpgradeEvidence(context, hand, proposedFriend).isPresent();
  }

  private Optional<NoTrumpDistribution> fullUpgradeEvidence(
      ContractContext context,
      EvaluatedHand hand,
      mighty.game.friend.FriendSelection proposedFriend) {
    var qualified = qualifyNoTrump(hand.kept(), plan(FULL_NO_TRUMP, hand.buried(), proposedFriend));
    if (qualified.isEmpty()) {
      return Optional.empty();
    }
    var plan = qualified.get();
    var published = publishedCandidate(context, hand, FULL_NO_TRUMP, plan.friend());
    var opening =
        NoTrumpOpeningPlanner.plan(
            hand.cards(),
            hand.buried(),
            plan.friend(),
            Bid.MAX_POINTS,
            published.contractHistory());
    return NoTrumpDistributionEvaluator.fullUpgradeEvidence(hand.cards(), hand.buried(), opening);
  }

  private FriendView publishedCandidate(
      ContractContext context,
      EvaluatedHand hand,
      Bid bid,
      mighty.game.friend.FriendSelection proposedFriend) {
    var history = new ArrayList<>(context.history());
    var current = context.current();
    if (context.phase() == GamePhase.DISCARD) {
      var seen = new ArrayList<>(hand.kept());
      seen.addAll(hand.buried());
      var draft = new DiscardView(context.self(), current, seen, context.auction());
      var upgrade = plan(bid, hand.buried(), proposedFriend);
      var declarations =
          PreparationDeclarations.discardDeclarations(draft, context.awarded(), history, upgrade);
      appendDeclarations(history, declarations);
      current = bid;
    }
    var before =
        new FriendView(
            context.self(), current, hand.kept(), hand.buried(), history, context.auction());
    appendDeclarations(history, declarationSequence(before, context.awarded(), history, bid));
    return new FriendView(
        context.self(), bid, hand.kept(), hand.buried(), history, context.auction());
  }

  private Optional<Candidate> candidate(
      ContractContext context,
      EvaluatedHand hand,
      BidAssessment assessment,
      boolean unresolvedDisguise) {
    return candidateFrom(context, hand, assessment, unresolvedDisguise, 0);
  }

  private Optional<Candidate> candidateFrom(
      ContractContext context,
      EvaluatedHand hand,
      BidAssessment assessment,
      boolean unresolvedDisguise,
      int minimum) {
    if (!assessment.canCompete()) {
      return Optional.empty();
    }
    Trump trump = assessment.trump();
    if (!unresolvedDisguise
        && context.phase() == GamePhase.DISCARD
        && abandonsTrump(context.current().trump(), trump, hand)) {
      return Optional.empty();
    }
    // 신규 진입 기본값이 현재 공약보다 높아도 이미 낙찰된 합법 공약의 운영은 비교합니다.
    int start =
        context.current().trump() == trump
            ? context.current().points()
            : Math.max(context.current().points(), assessment.openingPoints());
    for (int points = Math.max(start, minimum); points <= assessment.ceilingPoints(); points++) {
      var bid = new Bid(points, trump);
      if (!ContractChangeRules.canChange(
          context.awarded(), context.current(), bid, context.phase())) {
        continue;
      }
      var selection = friend.choose(context.friendView(bid, hand.kept(), hand.buried()));
      if (!bid.equals(context.current())) {
        selection = friend.choose(publishedCandidate(context, hand, bid, selection));
      }
      if (bid.equals(FULL_NO_TRUMP) && !approvedFullUpgrade(context, hand, selection)) {
        continue;
      }
      java.util.logging.Logger.getLogger("mighty.ai.contract").fine(
          () -> "AFTER_KITTY qualifying=" + bid);
      // 문양별로 조건을 충족한 첫 공약의 점수를 사용합니다.
      return Optional.of(new Candidate(bid, selection));
    }
    return Optional.empty();
  }

  private static boolean unresolvedShortFifteen(ContractContext context, BiddingHand seen) {
    var current = context.current();
    return current.equals(context.awarded())
        && current.points() == 15
        && current.trump() != Trump.NO_TRUMP
        && seen.trumpCount(current.trump()) <= 2;
  }

  private static boolean abandonsTrump(Trump current, Trump candidate, EvaluatedHand hand) {
    if (current == Trump.NO_TRUMP || current == candidate) {
      return false;
    }
    boolean allKnownTrumpBuried =
        hand.kept().stream()
            .noneMatch(
                card ->
                    card instanceof StandardCard standard
                        && current.matches(standard.suit())
                        && !standard.equals(mighty.game.rule.Rules.mighty(candidate)));
    return allKnownTrumpBuried
        && PublicContractHistory.suitOf(candidate)
        .map(suit -> hand.cards().ordinaryTopRunLength(suit, candidate) == 0)
        .orElse(true);
  }

  /**
   * 풀노 확정 전에 합법적인 풀 문양 선언으로 반환받을 주력을 공개합니다.
   */
  public List<Bid> declarations(FriendView view, Bid awarded, List<Bid> history) {
    return resolveContract(view, awarded, history).declarations();
  }

  public ContractResolution resolveContract(FriendView view, Bid awarded, List<Bid> history) {
    Bid selected = finalContract(view, awarded, history);
    return resolvePreparedContract(view, awarded, history, selected);
  }

  /**
   * 버림만 입력받은 경우에도 최종 노기루의 프렌드와 조커콜 계획을 같은 패로 확정합니다.
   */
  /** Retained-hand development partnership with its coherent opening. */
  public Optional<PreparationPlan> finalDevelopmentFriend(FriendView view) {
    return developmentFriendPlan(view,friend.chooseBaseline(view));
  }

  static Optional<PreparationPlan> developmentFriendPlan(FriendView view,FriendSelection selection) {
    if(view.contract().trump()==Trump.NO_TRUMP || !mighty.ai.PersonalStrategyDefaults.enabled(
        mighty.ai.PersonalStrategyDefaults.D19))return Optional.empty();
    var seen=new ArrayList<Card>(view.hand());seen.addAll(view.discardedCards());
    var discardView=new DiscardView(view.self(),view.contract(),seen,view.auction());
    var baseline=plan(view.contract(),view.discardedCards(),selection);
    var preferred=PromotionFriendComparison.preferLowOpening(discardView,baseline);
    if(!PromotionFriendComparison.developmentEligible(discardView,preferred))return Optional.empty();
    // Keep the already valid ordinary friend choice on timeout at a stateless
    // friend stage, rather than replacing it with an unpriced Joker.
    var group=PromotionFriendComparison.developmentGroup(seen,preferred,preferred.openingLead().orElseThrow());
    var current=group.stream().filter(c->c.plan().friend().equals(selection))
        .map(PromotionFriendComparison.Candidate::plan).findFirst();
    if(current.isEmpty())return Optional.empty();
    return Optional.of(PromotionFriendComparison.chooseSampledDevelopment(discardView,current.get()).withExactFriend());
  }
  public PreparationPlan finalNoTrumpFriend(FriendView view) {
    var candidate = plan(view.contract(), view.discardedCards(), friend.choose(view));
    var selected = qualifyNoTrump(view.hand(), candidate).orElse(candidate);
    return NoTrumpJokerOpening.finish(selected, view.hand());
  }

  /**
   * 이미 버림과 함께 평가한 공약의 공개 순서만 확정합니다. 다른 공약을 다시 탐색하지 않습니다.
   */
  public ContractResolution resolvePreparedContract(
      FriendView view, Bid awarded, List<Bid> history, Bid selected) {
    return new ContractResolution(selected, declarationSequence(view, awarded, history, selected));
  }

  private static PreparationPlan plan(
      Bid bid, List<Card> buried, mighty.game.friend.FriendSelection selection) {
    return new PreparationPlan(bid, buried, selection, "자기 패의 회수·상위 연결과 합법 변경 비용을 비교했습니다.");
  }

  private static List<Card> retained(List<Card> original, List<Card> buried) {
    var kept = new ArrayList<>(original);
    kept.removeAll(buried);
    return List.copyOf(kept);
  }

  private EvaluatedHand evaluate(List<Card> kept, List<Card> buried, Set<Trump> shortlist) {
    var cards = BiddingHand.from(kept);
    return new EvaluatedHand(kept, buried, cards, bids.assess(cards, buried, shortlist));
  }

  private EvaluatedHand evaluate(List<Card> kept, List<Card> buried) {
    var cards = BiddingHand.from(kept);
    return new EvaluatedHand(kept, buried, cards, bids.assess(cards, buried));
  }

  private record ContractContext(
      Seat self,
      Bid awarded,
      Bid current,
      List<Bid> history,
      GamePhase phase,
      List<PublicBid> auction) {

    DiscardView discardView(Bid bid, List<Card> cards) {
      return new DiscardView(self, bid, cards, auction);
    }

    FriendView friendView(Bid bid, List<Card> kept, List<Card> buried) {
      return new FriendView(self, bid, kept, buried, history, auction);
    }
  }

  private record EvaluatedHand(
      List<Card> kept, List<Card> buried, BiddingHand cards, List<BidAssessment> assessments) {

    BidAssessment assessment(Trump trump) {
      return assessments.stream().filter(value -> value.trump() == trump).findFirst().orElseThrow();
    }
  }

  private record Candidate(Bid bid, mighty.game.friend.FriendSelection friend) {

  }
}
