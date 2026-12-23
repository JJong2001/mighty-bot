package mighty.ai.evaluation;

import java.util.*;
import java.util.concurrent.*;

import java.util.stream.IntStream;
import mighty.ai.preparation.*;
import mighty.ai.planning.NamedKingEntryPlan;
import mighty.ai.planning.MightySideResolution;
import mighty.application.round.RoundPreparation;
import mighty.application.round.RoundService;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.round.*;
import mighty.game.round.ChipEvaluation;
import mighty.model.*;

/** 준비를 확정한 후보의 대국 평가를 공유합니다. 배분 순서·표본 수·정산 기준을 보존합니다. */
public final class PreparedRoundEvaluator {

  // 브리지 동등성 검사는 두 호출 모두 같은 8개 배분을 완료해야 한다.
  private static final boolean FIXED_DISCARD_SAMPLE =
      Boolean.getBoolean("mighty.verification.fixedDiscardSample");
  private static final int KNOWN_KITTY_SAMPLES = 32;
  private static final int CONFIRM_KNOWN_KITTY_SAMPLES = 128;
  private static final Map<PreparedEvaluationKey, List<Outcome>> PREPARED_CACHE =
      new ConcurrentHashMap<>();
  private static final List<Seat> SEATS =
      IntStream.range(0, GameMode.PLAYING_PLAYER_COUNT).mapToObj(Seat::new).toList();
  private static final PlayOrder ORDER =
      PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, SEATS), new HashSet<>(SEATS));
  private static final Seat DECLARER = SEATS.get(0);
  private static final RoundService ROUND_SERVICE = RoundService.strategic();
  private static final RoundService CONTRACT_TRIAL_SERVICE = new RoundService(
      new mighty.ai.preparation.RuleDiscardPolicy(), new RuleFriendPolicy(),
      new mighty.ai.play.RulePlayPolicy()::chooseForContractTrial);
  private static final RoundPreparation ROUND_PREPARATION =
      new RoundPreparation(new PreparationPlanner(), new RuleFriendPolicy());

  private final java.util.function.LongSupplier nanoTime;
  private final java.util.function.LongSupplier riskClock;

  public PreparedRoundEvaluator() {
    this(System::nanoTime);
  }

  public PreparedRoundEvaluator(java.util.function.LongSupplier nanoTime) {
    this(nanoTime, System::nanoTime);
  }

  private PreparedRoundEvaluator(java.util.function.LongSupplier nanoTime,
      java.util.function.LongSupplier riskClock) {
    this.nanoTime = Objects.requireNonNull(nanoTime);
    this.riskClock = Objects.requireNonNull(riskClock);
  }

  /** Research-only sample clock. Pair counts and approval criteria remain unchanged. */
  public static PreparedRoundEvaluator withResearchClock(java.util.function.LongSupplier clock) {
    return new PreparedRoundEvaluator(clock, clock);
  }

  public record Score(double mean, int wins) {}

  /** 모든 후보의 정산을 끝낸 배분만 누적한다. 동률이면 앞선 후보를 유지한다. */
  public PreparationPlan chooseDiscard(List<Bid> history, List<Card> seen, List<PreparationPlan> plans,
      List<PublicBid> auction) {
    return chooseDiscard(history, seen, plans, auction, ComparisonMode.LIVE, nanoTime.getAsLong() + CHOICE_BUDGET_NANOS);
  }

  public record JointChoice(PreparationPlan plan, boolean joint) {}

  /** Share the existing live screening deadline with the optional comparison and its fallback. */
  public JointChoice chooseJointDiscard(List<Bid> history, List<Card> seen, List<PreparationPlan> ordinary,
      List<PreparationPlan> representatives, List<PublicBid> auction,
      java.util.function.UnaryOperator<PreparationPlan> finalizeLegacy) {
    long start = nanoTime.getAsLong();
    long deadline = start + CHOICE_BUDGET_NANOS;
    // Decide the ordinary fallback first. By default it keeps the legacy
    // budget; the explicit shared-budget experiment may stop it earlier.
    var memo = new PreparationReplayMemo();
    boolean shared = Boolean.getBoolean(PreparationReplayMemo.SHARED_RISK_DEADLINE);
    // Reserve part of the *existing* 2s window. No risk threshold or required
    // pair count is reduced, and a timed-out proof is never approval.
    long screeningDeadline = shared ? start+CHOICE_BUDGET_NANOS*2/3 : deadline;
    if (shared) memo.shareRiskDeadline(nanoTime,screeningDeadline);
    var trace=java.util.logging.Logger.getLogger("mighty.ai.contract");
    boolean profile=trace.isLoggable(java.util.logging.Level.FINE);
    long legacyStart=profile?System.nanoTime():0L;
    var original=chooseDiscard(history, seen, ordinary, auction, ComparisonMode.LIVE,screeningDeadline,memo);
    long afterOrdinary=profile?System.nanoTime():0L;
    var legacy=finalizeLegacy.apply(original);
    if(profile)trace.fine("E04 stages ordinaryWithRiskNs="+(afterOrdinary-legacyStart)
        +" finalizeNs="+(System.nanoTime()-afterOrdinary));
    long legacyNanos = nanoTime.getAsLong() - start;
    if (nanoTime.getAsLong() >= deadline) {
      memo.report(legacyNanos,false);
      java.util.logging.Logger.getLogger("mighty.ai.contract")
          .fine("E02 timeout stage=before-screen completed=0 fallback=legacy");
      return new JointChoice(legacy, false);
    }
    var qualified = shared ? representatives.stream().filter(p ->
        !NoTrumpRebidRisk.requiresPreparedConfirmation(history.get(history.size()-1),seen,p)
            || memo.verifiedRisk(p,legacy) || p.equals(legacy)).toList() : representatives;
    if(shared)java.util.logging.Logger.getLogger("mighty.ai.contract").fine(() ->
        "E04 shortlist approved="+qualified.size()+"/"+representatives.size()+" before joint screen");
    long jointStart=profile?System.nanoTime():0L;
    var joint = JointContractComparison.choose(history, seen, legacy, qualified, auction,
        CONTRACT_TRIAL_SERVICE, ROUND_SERVICE, nanoTime, deadline, memo);
    if(profile)trace.fine("E04 stages jointNs="+(System.nanoTime()-jointStart)+" changed="+joint.isPresent());
    memo.report(legacyNanos,true);
    return joint.map(plan -> new JointChoice(plan, true)).orElseGet(() -> new JointChoice(legacy, false));
  }

  private static boolean stagedRecovery(List<PreparationPlan> plans, List<Bid> history, List<Card> seen) {
    if (!mighty.ai.PersonalStrategyDefaults.enabled(mighty.ai.PersonalStrategyDefaults.STAGED_RECOVERY)
        || plans.size() != 3 || history.isEmpty() || plans.get(0).friend() != SpecialFriend.NONE
        || plans.get(1).friend() != SpecialFriend.FIRST_TRICK
        || !(plans.get(2).friend() instanceof CardFriend)) return false;
    var current = history.get(history.size() - 1);
    return current.trump() == Trump.NO_TRUMP && current.points() < Bid.MAX_POINTS
        && plans.stream().allMatch(p -> p.contract().equals(current) && p.publicReturn().isEmpty()
            && !NoTrumpRebidRisk.requiresMidrangeConfirmation(current, seen, p))
        && plans.stream().skip(1).allMatch(p -> "FRIEND_RECOVERY".equals(p.reason()));
  }

  public PreparationPlan compareSampledFinalists(List<Bid> history, List<Card> seen,
      List<PreparationPlan> finalists, Optional<PreparationPlan> alternateDenomination,
      List<PublicBid> auction, boolean confirmed) {
    long deadline = nanoTime.getAsLong() + CHOICE_BUDGET_NANOS;
    var mode = confirmed ? ComparisonMode.SAMPLED : ComparisonMode.SAMPLED_SOLO;
    PreparationPlan selected;
    if (stagedRecovery(finalists, history, seen)) {
      // Same eight deals and deadline. A timeout preserves the last completed
      // duel. The second duel reuses the winner's exact trial on each deal.
      var memo = new PreparationReplayMemo();
      var incumbent = chooseDiscard(history, seen, finalists.subList(0, 2), auction,
          mode, deadline, memo);
      selected = chooseDiscard(history, seen, List.of(incumbent, finalists.get(2)), auction,
          mode, deadline, memo);
    } else {
      selected = chooseDiscard(history, seen, finalists, auction, mode, deadline);
    }
    // Keep the existing full-contract refinement. If it kept a non-full
    // contract, spend the remaining budget checking one other denomination.
    if (!confirmed || selected.contract().points() == Bid.MAX_POINTS || alternateDenomination.isEmpty())
      return selected;
    var challenger = alternateDenomination.orElseThrow();
    if ((selected.contract().trump() == Trump.NO_TRUMP) == (challenger.contract().trump() == Trump.NO_TRUMP))
      return selected;
    return chooseDiscard(history, seen, List.of(selected, challenger), auction,
        ComparisonMode.CONFIRM_MIDRANGE, deadline);
  }

  /** Separate bounded paired screen and independent risk proof for an
   * operationally distinct side resolution. Keep the already-priced plan
   * if either fixed sample cannot finish or the evidence is insufficient. */
  public PreparationPlan compareMightySideResolution(List<Bid> history,List<Card> seen,
      PreparationPlan baseline,List<PreparationPlan> alternatives,List<PublicBid> auction) {
    if(alternatives.isEmpty()) return baseline;
    var finalists=new ArrayList<PreparationPlan>();finalists.add(baseline);
    alternatives.stream().filter(p->!p.equals(baseline)).forEach(finalists::add);
    if(finalists.size()==1) return baseline;
    long deadline=nanoTime.getAsLong()+CHOICE_BUDGET_NANOS;
    var candidate=chooseDiscard(history,seen,finalists,auction,ComparisonMode.SIDE_RESOLUTION_SCREEN,deadline);
    if(candidate.equals(baseline)) return baseline;
    return chooseDiscard(history,seen,List.of(baseline,candidate),auction,
        ComparisonMode.CONFIRM_SIDE_RESOLUTION,nanoTime.getAsLong()+CHOICE_BUDGET_NANOS);
  }

  private static boolean sameMightyCashAlternatives(List<Card> seen,
      PreparationPlan cash, PreparationPlan alternative) {
    if (cash.contract().trump() == Trump.NO_TRUMP
        || !cash.contract().equals(alternative.contract())
        || !cash.friend().equals(alternative.friend())
        || !cash.discarded().equals(alternative.discarded())
        || cash.secondLead().isEmpty() || !cash.secondLead().equals(alternative.secondLead())
        || cash.openingLead().equals(alternative.openingLead())) return false;
    var kept = new ArrayList<>(seen);
    kept.removeAll(cash.discarded());
    return cash.openingLead().isPresent()
        && cash.openingLead().equals(mighty.ai.planning.SideSupport.mightySingletonCash(
            kept, cash.discarded(), cash.contract().trump(), cash.friend()));
  }

  private enum ComparisonMode { LIVE, SAMPLED_SOLO, SAMPLED, CONFIRM_FULL_NT, CONFIRM_RETURN_QUICK, CONFIRM_RETURN_LIVE, CONFIRM_MIDRANGE, SIDE_RESOLUTION_SCREEN, CONFIRM_SIDE_RESOLUTION, CONFIRM_DOUBLE_BLOCKER }

  private static final long CHOICE_BUDGET_NANOS = 2_000_000_000L;
  private static final Bid FULL_NO_TRUMP = new Bid(Bid.MAX_POINTS, Trump.NO_TRUMP);

  private PreparationPlan chooseDiscard(List<Bid> history, List<Card> seen,
      List<PreparationPlan> plans, List<PublicBid> auction, ComparisonMode mode, long deadline) {
    return chooseDiscard(history, seen, plans, auction, mode, deadline, null);
  }

  private PreparationPlan chooseDiscard(List<Bid> history, List<Card> seen,
      List<PreparationPlan> plans, List<PublicBid> auction, ComparisonMode mode, long deadline,
      PreparationReplayMemo memo) {
    return chooseDiscard(history, seen, plans, auction, mode, deadline, memo, null);
  }

  private static final class ReturnProof {
    List<List<Integer>> payments = List.of();
    List<List<Boolean>> collapsed = List.of();
    List<List<Boolean>> backruns = List.of();
  }

  private PreparationPlan chooseDiscard(List<Bid> history, List<Card> seen,
      List<PreparationPlan> plans, List<PublicBid> auction, ComparisonMode mode, long deadline,
      PreparationReplayMemo memo, ReturnProof proof) {
    var baseline = plans.get(0);
    if (plans.size() == 1) return baseline;
    var key = seen.stream().map(Card::toCode).sorted().toList().toString();
    var random = new Random((mode == ComparisonMode.CONFIRM_RETURN_QUICK || mode == ComparisonMode.CONFIRM_RETURN_LIVE)
        ? key.hashCode() ^ 0x2f4a219b
        : mode == ComparisonMode.CONFIRM_SIDE_RESOLUTION ? key.hashCode() ^ 0x3af820d1
        : mode == ComparisonMode.CONFIRM_DOUBLE_BLOCKER ? key.hashCode() ^ 0x29f4aa83
        : mode == ComparisonMode.CONFIRM_FULL_NT ? key.hashCode() ^ 0x4f2b38a1 : key.hashCode());
    var unseen = DeckFactory.create().stream().filter(c -> !seen.contains(c)).toList();
    // For a named ordinary-card handoff, reduce accidental imbalance in
    // which seat can return the suit, while keeping the uniform unknown-deck prior.
    var returnDeals = mode == ComparisonMode.CONFIRM_MIDRANGE
        ? ReturnStratifiedDeals.create(seen, plans.get(1), key.hashCode()) : Optional.<ReturnStratifiedDeals>empty();
    // Shadow experiment only, and never stack auction resampling on top of
    // the established named-friend return stratification.
    var auctionDeals = returnDeals.isEmpty() && mode != ComparisonMode.SAMPLED_SOLO
        ? AuctionPosteriorDeals.experimental(unseen, auction) : Optional.<AuctionPosteriorDeals>empty();
    var totals = new int[plans.size()];
    var risks = java.util.stream.IntStream.range(0, plans.size())
        .mapToObj(i -> new MainSuitRisk()).toList();
    var samples = java.util.stream.IntStream.range(0, plans.size())
        .mapToObj(i -> new ArrayList<Integer>()).toList();
    var outcomes = java.util.stream.IntStream.range(0, plans.size())
        .mapToObj(i -> new ArrayList<Outcome>()).toList();
    var collapseRows = java.util.stream.IntStream.range(0, plans.size())
        .mapToObj(i -> new ArrayList<Boolean>()).toList();
    var backrunRows = java.util.stream.IntStream.range(0, plans.size())
        .mapToObj(i -> new ArrayList<Boolean>()).toList();
    int completed = 0;
    var backruns = new int[plans.size()];
    boolean includesFull = plans.stream().skip(1).anyMatch(plan -> plan.contract().points() == Bid.MAX_POINTS);
    int sampleLimit = mode == ComparisonMode.CONFIRM_RETURN_LIVE ? 4
        : mode == ComparisonMode.CONFIRM_MIDRANGE ? 32
        : mode == ComparisonMode.CONFIRM_FULL_NT || mode == ComparisonMode.CONFIRM_RETURN_QUICK
            || mode == ComparisonMode.CONFIRM_SIDE_RESOLUTION
            || mode == ComparisonMode.CONFIRM_DOUBLE_BLOCKER
            || (mode == ComparisonMode.SAMPLED && includesFull && plans.stream().noneMatch(p -> p.publicReturn().isPresent())) ? 24 : 8;
    var playPolicy = mode == ComparisonMode.CONFIRM_FULL_NT || mode == ComparisonMode.CONFIRM_RETURN_LIVE
        ? ROUND_SERVICE : CONTRACT_TRIAL_SERVICE;
    var resolved = new ResolvedPreparation[plans.size()];
    try (var seats = ChipEvaluation.synthetic()) {
      draws: for (int draw = 0; draw < sampleLimit; draw++) {
        var payments = new Outcome[plans.size()];
        var lostMain = new RoundResult[plans.size()];
        var backrun = new boolean[plans.size()];
        var pool = returnDeals.map(ReturnStratifiedDeals::next).or(() -> auctionDeals.map(d -> d.next(random))).orElseGet(() -> {
          var shuffled = new ArrayList<>(unseen);
          Collections.shuffle(shuffled, random);
          return shuffled;
        });
        try (var allocation = ChipEvaluation.withDraw(pool, key)) {
          for (int i = 0; i < plans.size(); i++) {
            if (Thread.currentThread().isInterrupted()) throw new CancellationException();
            if (!FIXED_DISCARD_SAMPLE && nanoTime.getAsLong() - deadline >= 0) break draws;
            var round = createRound(seen.subList(0, 10), history.get(0), seen.subList(10, 13), pool, auction);
            for (int h = 1; h < history.size(); h++) {
              var bid = history.get(h);
              if (!bid.equals(round.contract())) round.reviseContract(DECLARER, bid);
            }
            round.takeKitty(DECLARER);
            // 같은 13장과 공개 이력에서 확정한 선언·버림·초구를 모든 배분에 재사용한다.
            if (resolved[i] == null) resolved[i] = resolvePreparation(round, plans.get(i));
            else applyPreparation(round, resolved[i]);
            var trial = memo == null || playPolicy != CONTRACT_TRIAL_SERVICE ? null
                : memo.trial(seen,history,auction,pool,resolved[i],playPolicy,
                    () -> completeReplay(round,playPolicy));
            payments[i] = trial == null ? playResolved(round, playPolicy) : asOutcome(trial);
            var result = trial == null ? round.result().orElseThrow() : trial.result();
            if (MainSuitRisk.collapsed(result, trial == null ? round.history() : trial.history())) lostMain[i] = result;
            backrun[i] = result.teamPoints() <= result.contract().points() - 10;
          }
          for (int i = 0; i < totals.length; i++) {
            outcomes.get(i).add(payments[i]);
            totals[i] += payments[i].settlement();
            samples.get(i).add(payments[i].settlement());
            if (lostMain[i] != null) risks.get(i).record(true, lostMain[i]);
            if (backrun[i]) backruns[i]++;
            if (proof != null) {
              collapseRows.get(i).add(lostMain[i] != null);
              backrunRows.get(i).add(backrun[i]);
            }
          }
          completed++;
          if (memo != null && mode == ComparisonMode.LIVE)
            memo.legacyPair(pool, returnDeals.isEmpty() && auctionDeals.isEmpty());
          // Stop an unpromising comparison early, but never accept on a prefix.
          if (mode == ComparisonMode.CONFIRM_MIDRANGE && completed == sampleLimit / 2
              && (totals[1] <= totals[0] || backruns[1] > backruns[0])) break draws;
        }
      }
    }
    if (mode != ComparisonMode.LIVE) {
      // Require every paired deal. Never promote on a lucky time-limited prefix.
      var trace = java.util.logging.Logger.getLogger("mighty.ai.contract");
      trace.fine(() -> "SAMPLED_FINALISTS mode=" + mode + " cap=" + sampleLimit
          + " samples=" + samples + " backruns=" + Arrays.toString(backruns) + " plans=" + plans);
      if (completed != sampleLimit) return baseline;
      if (mode == ComparisonMode.CONFIRM_RETURN_QUICK && proof != null) {
        proof.payments = samples.stream().map(List::copyOf).toList();
        proof.collapsed = collapseRows.stream().map(List::copyOf).toList();
        proof.backruns = backrunRows.stream().map(List::copyOf).toList();
      }
      if (mode == ComparisonMode.CONFIRM_RETURN_LIVE && proof != null) {
        // These are fixed, corresponding deals from the *independent* 24-pair
        // bank, not four extra independent samples or a new EV estimate.
        boolean parity = true;
        for (int i=0; i<plans.size(); i++) {
          parity &= samples.get(i).equals(proof.payments.get(i).subList(0,sampleLimit))
              && collapseRows.get(i).equals(proof.collapsed.get(i).subList(0,sampleLimit))
              && backrunRows.get(i).equals(proof.backruns.get(i).subList(0,sampleLimit));
        }
        trace.fine("PUBLIC_RETURN_POLICY_PARITY pairs=" + completed + " exact=" + parity);
        return parity ? plans.get(1) : baseline;
      }
      int best = 0;
      int nonFragile = 0;
      var active = history.get(history.size()-1);
      for (int i = 1; i < plans.size(); i++) {
        boolean changesContract = mode != ComparisonMode.SAMPLED_SOLO
            && !plans.get(i).contract().equals(plans.get(best).contract());
        if (((changesContract || plans.get(i).publicReturn().isPresent() || MightySideResolution.ROUTE.equals(plans.get(i).reason())) && backruns[i] > backruns[best])
            || risks.get(i).needsConfirmationOver(risks.get(best)))
          continue;
        boolean firstSideChallenger = mode==ComparisonMode.SIDE_RESOLUTION_SCREEN && best==0;
        if (firstSideChallenger ? totals[i]<=totals[best]
            : !PairedSettlementComparison.hasClearGain(samples.get(best), samples.get(i))) continue;
        var candidate = plans.get(i);

        if (mode == ComparisonMode.SAMPLED && candidate.contract().equals(FULL_NO_TRUMP)) {
          // Confirm a fast 20NT winner on fresh deals using actual play. If the
          // restricted trial cannot finish, keep the best already-tested fallback.
          var confirmed = candidate.publicReturn().isPresent()
              ? confirmPublicReturn(history, seen, plans.get(best), candidate, auction, deadline, memo, false)
              : chooseDiscard(history, seen, List.of(plans.get(best), candidate),
                  auction, ComparisonMode.CONFIRM_FULL_NT, deadline, memo);
          if (!confirmed.equals(candidate)) continue;
        }
        best = i;
        if (!NoTrumpRebidRisk.requiresMidrangeConfirmation(active,seen,candidate)
            || candidate.contract().points()==Bid.MAX_POINTS) nonFragile=i;
      }
      if(mode==ComparisonMode.SAMPLED && best!=nonFragile
          && plans.get(best).contract().points()<Bid.MAX_POINTS
          && NoTrumpRebidRisk.requiresMidrangeConfirmation(active,seen,plans.get(best))) {
        return chooseDiscard(history,seen,List.of(plans.get(nonFragile),plans.get(best)),auction,
            ComparisonMode.CONFIRM_DOUBLE_BLOCKER,deadline,memo);
      }
      return plans.get(best);
    }
    int best = 0;
    var trace = java.util.logging.Logger.getLogger("mighty.ai.contract");
    if (trace.isLoggable(java.util.logging.Level.FINE)) {
      for (int i = 0; i < totals.length; i++)
        trace.fine("FINAL_SETTLEMENT candidate=" + plans.get(i).contract()
            + " total=" + totals[i] + " samples=" + completed
            + " discarded=" + plans.get(i).discarded() + " friend=" + plans.get(i).friend()
            + " opening=" + plans.get(i).openingLead() + " second=" + plans.get(i).secondLead());
    }
    for (int i = 1; i < totals.length; i++) {
      if (plans.get(i).publicReturn().isEmpty() && totals[i] > totals[best]) best = i;
    }
    // A new public handoff competes with the best executable ordinary plan,
    // even when both end at the same denomination; an opening screen is
    // not enough to price the unobserved friend return.
    if (completed >= 3) {
      int safer = -1;
      for (int i = 0; i < totals.length; i++) {
        if (plans.get(i).publicReturn().isEmpty()
            && !plans.get(i).contract().equals(plans.get(best).contract())
            && risks.get(best).needsConfirmationOver(risks.get(i))
            && (safer < 0 || totals[i] > totals[safer])) safer = i;
      }
      if (safer >= 0 && !PairedSettlementComparison.hasClearGain(samples.get(safer), samples.get(best)))
        best = safer;
    }
    // 한 배분의 대박만으로 공약이나 팀 구성을 바꾸지 않는다.
    if (switchesPlan(baseline, plans.get(best))
        && !PairedSettlementComparison.enoughForSwitch(samples.get(0), samples.get(best))) {
      trace.fine("INSUFFICIENT_PAIRED_EVIDENCE draws=" + completed);
      best = 0;
    }
    // 지정 프렌드의 승격 또는 콜 진입을 버리고 독박을 가거나 콜을 묻는 전환은
    // 같은 배분에서 개선 하한이 양수일 때만 받아들인다.
    if (baseline.contract().trump() == Trump.NO_TRUMP && baseline.contract().points() >= 17
        && baseline.friend() instanceof CardFriend named && named.card() instanceof StandardCard
        && !baseline.discarded().contains(mighty.game.rule.Rules.gun(Trump.NO_TRUMP))
        && seen.contains(mighty.game.rule.Rules.gun(Trump.NO_TRUMP))
        && (plans.get(best).friend() == SpecialFriend.NONE
            || plans.get(best).discarded().contains(mighty.game.rule.Rules.gun(Trump.NO_TRUMP)))
        && !PairedSettlementComparison.hasClearGain(samples.get(0), samples.get(best))) {
      best = 0;
    }
    // Same-burial openings both retain the same cards and ally. Replace the structural
    // cash-and-void default only on meaningful paired gain, not the largest raw sum.
    if (best != 0 && sameMightyCashAlternatives(seen, baseline, plans.get(best))
        && (completed < sampleLimit || !PairedSettlementComparison.hasClearGain(samples.get(0), samples.get(best)))) {
      trace.fine("INSUFFICIENT_MIGHTY_CASH_GAIN draws=" + completed);
      best = 0;
    }
    var ledger = ChipEvaluation.current();
    if (ledger != null && completed >= 3) {
      int balance = ledger.table().balances().get(ledger.declarer());
      int preferred = best;
      for (int i = 0; i < plans.size(); i++) {
        if (plans.get(i).publicReturn().isEmpty() && !risks.get(i).needsConfirmationOver(risks.get(best))
            && securesProfit(balance, outcomes.get(i), outcomes.get(best))
            && (preferred == best || totals[i] > totals[preferred])) preferred = i;
      }
      if (preferred != best) trace.fine("SECURE_GAME_PROFIT balance=" + balance
          + " immediate=" + totals[best] + " ending=" + totals[preferred]);
      best = preferred;
    }
    var activeContract = history.get(history.size() - 1);
    if (NoTrumpRebidRisk.requiresPreparedConfirmation(activeContract, seen, plans.get(best))) {
      int stay = -1;
      for (int i = 0; i < plans.size(); i++) {
        if (plans.get(i).contract().equals(activeContract)
            && (!plans.get(best).requestsNoTrumpSupportTrial() || !plans.get(i).requestsNoTrumpSupportTrial())
            && (stay < 0 || totals[i] > totals[stay])) stay = i;
      }
      if (stay >= 0) {
        var confirmation = confirmRiskyUpgrade(history, seen, unseen, auction,
            plans.get(stay), plans.get(best), key, memo);
        trace.fine("PREPARED_UPGRADE_CONFIRM contract=" + plans.get(best).contract()
            + " pairs=" + confirmation.pairs() + " lowerGain=" + confirmation.lowerBound()
            + " accepted=" + confirmation.accepted());
        var priced = confirmation.accepted() ? plans.get(best)
            : alternateNamedEntry(history, seen, unseen, auction, plans, totals, completed, stay, best, key, memo)
                .orElse(plans.get(stay));
        return comparePublicReturn(history,seen,auction,plans,totals,completed,priced,deadline,memo);
      }
    }
    if (plans.get(best).contract().equals(activeContract)) {
      var alternate = alternateNamedEntry(
          history, seen, unseen, auction, plans, totals, completed, best, -1, key, memo);
      if (alternate.isPresent()) return comparePublicReturn(history,seen,auction,plans,totals,completed,alternate.get(),deadline,memo);
    }
    var withReturn = comparePublicReturn(history,seen,auction,plans,totals,completed,plans.get(best),deadline,memo);
    if (!withReturn.equals(plans.get(best))) return withReturn;
    var selected = plans.get(best);
    if (trace.isLoggable(java.util.logging.Level.FINE)) {
      for (int i = 0; i < plans.size(); i++) {
        String reason = completed == 0 ? "NO_COMPLETED_SAMPLE"
            : i == best ? "PROVISIONAL_BEST"
            : totals[i] > totals[best] ? "MAIN_SUIT_RISK"
            : totals[i] == totals[best] ? "TIED" : "LOWER_SETTLEMENT";
        trace.fine(reason + " draws=" + completed + " plan=" + plans.get(i));
      }
    }
    // 명목 정산의 기존 확인 표본은 낙찰 후 바닥 전 변경이 없는 경우에만 재사용할 수 있다.
    if (ChipEvaluation.current() != null || history.stream().distinct().count() != 1
        || completed < 2) return selected;
    var current = history.get(0);
    // 초구를 위임한 경우 실전 프렌드 결정이 후보 생성 시 지정과 다를 수 있다.
    var finalists = new ArrayList<>(plans);
    for (int i = 0; i < plans.size(); i++) {
      var plan = plans.get(i);
      if (!plan.friend().equals(resolved[i].friend()))
        finalists.set(i, new PreparationPlan(plan.contract(), plan.discarded(),
            resolved[i].friend(), plan.reason(), plan.openingLead(), plan.secondLead(), plan.publicReturn()));
    }
    selected = finalists.get(best);
    var initial = selected;
    for (int i = 0; i < plans.size(); i++) {
      if (i == best) continue;
      if (completed >= 3 && !plans.get(i).contract().equals(plans.get(best).contract())
          && risks.get(i).needsConfirmationOver(risks.get(best))
          && !PairedSettlementComparison.hasClearGain(samples.get(best), samples.get(i))) continue;
      var other = finalists.get(i);
      if (other.publicReturn().isPresent()) continue;
      if (NoTrumpRebidRisk.requiresPreparedConfirmation(activeContract, seen, other)) continue;
      boolean fallback = other.openingLead().isEmpty() || initial.openingLead().isEmpty();
      boolean sharedPlan = other.contract().equals(initial.contract())
          && (other.openingLead().equals(initial.openingLead())
              || other.friend().equals(initial.friend()));
      if ((!fallback && !sharedPlan) || totals[best] - totals[i] > 4 * completed) continue;
      if (compareContracts(current, seen, other, selected, auction) > 0) selected = other;
    }
    var confirmed = selected;
    trace.fine(() -> "CONFIRMED_PLAN " + confirmed);
    return selected;
  }

  /**
   * If a double-blocked NT route remains the provisional choice, give the
   * strongest legal suited plan one independent matched comparison, even
   * if the small broad screen ranked it lower. Never change contract on
   * an incomplete proof or simply because the NT marker is present.
   */
  private PreparationPlan challengeRiskyNoTrumpStay(List<Bid> history,List<Card> seen,List<PublicBid> auction,
      List<PreparationPlan> plans,int[] totals,int completed,PreparationPlan baseline,long deadline,
      PreparationReplayMemo memo){
    if(!NoTrumpRebidRisk.doubleBlockerExposure(seen,baseline))return baseline;
    int challenger=-1;
    for(int i=0;i<plans.size();i++){
      var p=plans.get(i);
      if(p.contract().trump()==Trump.NO_TRUMP||p.publicReturn().isPresent())continue;
      if(completed<3){challenger=i;break;}
      if(challenger<0||totals[i]>totals[challenger])challenger=i;
    }
    if(challenger<0)return baseline;
    long proofDeadline=memo!=null&&memo.sharedRisk()?deadline:nanoTime.getAsLong()+CHOICE_BUDGET_NANOS;
    var chosen=chooseDiscard(history,seen,List.of(baseline,plans.get(challenger)),auction,
        ComparisonMode.CONFIRM_DOUBLE_BLOCKER,proofDeadline,memo);
    java.util.logging.Logger.getLogger("mighty.ai.contract").fine("DOUBLE_BLOCKER_DENOMINATION baseline="
        +baseline.contract()+" challenger="+plans.get(challenger).contract()+" selected="+chosen.contract());
    return chosen;
  }

  private PreparationPlan comparePublicReturn(List<Bid> history, List<Card> seen,
      List<PublicBid> auction, List<PreparationPlan> plans, int[] totals, int completed,
      PreparationPlan baseline, long deadline, PreparationReplayMemo memo) {
    baseline=challengeRiskyNoTrumpStay(history,seen,auction,plans,totals,completed,baseline,deadline,memo);
    int stay = plans.indexOf(baseline);
    if (stay < 0 || baseline.publicReturn().isPresent()) return baseline;
    int challenger = -1;
    for (int i=0;i<plans.size();i++) {
      if (!plans.get(i).publicReturn().isPresent()) continue;
      // A time-limited prefix cannot reject an unpriced return. With fewer
      // than three matched deals, try only the structurally first candidate
      // in its bounded proof; do not treat a partial sum as reliable EV.
      if (completed < 3) { challenger=i; break; }
      if (totals[i] > totals[stay] && (challenger < 0 || totals[i] > totals[challenger]))
        challenger=i;
    }
    if(challenger < 0) return baseline;
    // Compare against the confirmed ordinary plan, not the provisional
    // leader. An ordinary-risk early return must not omit public handoffs.
    boolean independent = memo == null || !memo.sharedRisk();
    long proofDeadline = independent ? nanoTime.getAsLong() + CHOICE_BUDGET_NANOS : deadline;
    return confirmPublicReturn(history,seen,baseline,plans.get(challenger),auction,proofDeadline,memo,independent);
  }

  private PreparationPlan confirmPublicReturn(List<Bid> history, List<Card> seen,
      PreparationPlan baseline, PreparationPlan candidate, List<PublicBid> auction,
      long deadline, PreparationReplayMemo memo, boolean liveRequest) {
    // A cheap broad screen is not a full-contract proof. Require 24 fresh
    // matched trials with positive conservative gain and no extra backrun.
    // Then replay four preselected matching pairs with actual play. Only
    // exact settlement/collapse parity validates the lightweight proof.
    // If either phase is incomplete, retain the already-priced baseline.
    var pair = List.of(baseline, candidate);
    var proof = new ReturnProof();
    var quick = chooseDiscard(history, seen, pair, auction, ComparisonMode.CONFIRM_RETURN_QUICK,
        deadline, memo, proof);
    if (!quick.equals(candidate)) return baseline;
    // Live preparation already uses separate 2s risk confirmation stages.
    // A nested sample or shared joint request cannot extend its outer clock.
    long liveDeadline = liveRequest ? nanoTime.getAsLong() + CHOICE_BUDGET_NANOS : deadline;
    return chooseDiscard(history, seen, pair, auction, ComparisonMode.CONFIRM_RETURN_LIVE,
        liveDeadline, memo, proof);
  }

  private static boolean switchesPlan(PreparationPlan current, PreparationPlan alternative) {
    return !current.contract().equals(alternative.contract())
        || !current.friend().equals(alternative.friend());
  }

  // The small screen orders explicit friend/lead alternatives, but must not
  // veto all of them before a paired confirmation against the current bid.
  private Optional<PreparationPlan> alternateNamedEntry(List<Bid> history,
      List<Card> seen, List<Card> unseen, List<PublicBid> auction, List<PreparationPlan> plans,
      int[] totals, int completed, int stay, int rejected, String key, PreparationReplayMemo memo) {
    if (completed < 3 || plans.stream().noneMatch(PreparedRoundEvaluator::explicitFriendAlternative))
      return Optional.empty();
    var options = new LinkedHashMap<Bid, Integer>();
    for (int i = 0; i < plans.size(); i++) {
      var p = plans.get(i);
      if (i == rejected || !explicitFriendAlternative(p)
          || p.contract().points() <= plans.get(stay).contract().points()) continue;
      options.merge(p.contract(), i, (a,b) -> totals[a] >= totals[b] ? a : b);
    }
    var shortlist = options.values().stream()
        .sorted(Comparator.<Integer>comparingInt(i -> totals[i]).reversed()).limit(2).toList();
    PreparationPlan selected = null;
    double strongest = 0;
    var trace = java.util.logging.Logger.getLogger("mighty.ai.contract");
    for (int i : shortlist) {
      var alternative = plans.get(i);
      var confirmation = confirmRiskyUpgrade(
          history, seen, unseen, auction, plans.get(stay), alternative, key, memo);
      trace.fine("EXPLICIT_FRIEND_ALTERNATIVE route=" + alternative.reason() + " contract=" + alternative.contract()
          + " pairs=" + confirmation.pairs() + " lowerGain=" + confirmation.lowerBound()
          + " accepted=" + confirmation.accepted());
      if (confirmation.accepted() && confirmation.lowerBound() > strongest) {
        selected = alternative;
        strongest = confirmation.lowerBound();
      }
    }
    return Optional.ofNullable(selected);
  }

  private static boolean explicitFriendAlternative(PreparationPlan plan) {
    return plan.reason().equals(NamedKingEntryPlan.ROUTE)
        || plan.requestsNoTrumpSupportTrial();
  }

  record RebidConfirmation(boolean accepted, int pairs, double lowerBound) {}

  private RebidConfirmation confirmRiskyUpgrade(List<Bid> history, List<Card> seen,
      List<Card> unseen, List<PublicBid> auction, PreparationPlan stay, PreparationPlan upgrade,
      String key) {
    return confirmRiskyUpgrade(history,seen,unseen,auction,stay,upgrade,key,null);
  }

  private RebidConfirmation confirmRiskyUpgrade(List<Bid> history, List<Card> seen,
      List<Card> unseen, List<PublicBid> auction, PreparationPlan stay, PreparationPlan upgrade,
      String key, PreparationReplayMemo memo) {
    long start=System.nanoTime();
    try {
      var proofKey=memo!=null&&memo.cacheRisk()?memo.proofKey(seen,history,auction,stay,upgrade,key):null;
      if(proofKey!=null){
        var saved=memo.riskProof(proofKey);
        if(saved!=null)return saved;
      }
      var outcome=confirmRiskyWork(history,seen,unseen,auction,stay,upgrade,key,memo);
      if(memo!=null)memo.completeRisk(proofKey,outcome,stay,upgrade);
      return outcome;
    } finally {
      if(memo!=null)memo.riskTime(System.nanoTime()-start);
    }
  }

  private RebidConfirmation confirmRiskyWork(List<Bid> history, List<Card> seen,
      List<Card> unseen, List<PublicBid> auction, PreparationPlan stay, PreparationPlan upgrade,
      String key, PreparationReplayMemo memo) {
    var insured = TrumpInsuranceComparison.mainForConfirmation(
        history.get(history.size() - 1), seen, upgrade);
    final int requiredPairs = insured.isPresent() && upgrade.contract().points() == 19 ? 32 : 24;
    final long budget = 2_000_000_000L;
    long start = riskClock.getAsLong();
    var oldPayments = new ArrayList<Integer>();
    var newPayments = new ArrayList<Integer>();
    var stayRisk = new MainSuitRisk();
    var upgradeRisk = new MainSuitRisk();
    int[] rawBackruns=new int[2];
    var covered = new ArrayList<TrumpInsuranceComparison.Outcome>();
    var exposed = new ArrayList<TrumpInsuranceComparison.Outcome>();
    var outside = new ArrayList<TrumpInsuranceComparison.OutsideShape>();
    var kept = plansKept(seen, stay, upgrade);
    var random = new Random((key + "|prepared-upgrade-confirm").hashCode());
    var plans = List.of(stay, upgrade);
    var resolved = new ResolvedPreparation[2];
    try (var seats = ChipEvaluation.synthetic()) {
      for (int draw = 0; draw < requiredPairs; draw++) {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException();
        if (riskClock.getAsLong() - start > budget || memo!=null&&memo.riskExpired())
          return new RebidConfirmation(false, oldPayments.size(), Double.NEGATIVE_INFINITY);
        var pool = new ArrayList<>(unseen);
        Collections.shuffle(pool, random);
        var payments = new int[2];
        try (var allocation = ChipEvaluation.withDraw(pool, key)) {
          for (int i = 0; i < plans.size(); i++) {
            if (Thread.currentThread().isInterrupted()) throw new CancellationException();
            if (riskClock.getAsLong() - start > budget || memo!=null&&memo.riskExpired())
              return new RebidConfirmation(false, oldPayments.size(), Double.NEGATIVE_INFINITY);
            var round = createRound(seen.subList(0, 10), history.get(0), seen.subList(10, 13), pool, auction);
            for (int h = 1; h < history.size(); h++) {
              var bid = history.get(h);
              if (!bid.equals(round.contract())) round.reviseContract(DECLARER, bid);
            }
            round.takeKitty(DECLARER);
            if (resolved[i] == null) resolved[i] = resolvePreparation(round, plans.get(i));
            else applyPreparation(round, resolved[i]);
            var trial=memo==null?null:memo.trial(seen,history,auction,pool,resolved[i],CONTRACT_TRIAL_SERVICE,
                () -> completeReplay(round,CONTRACT_TRIAL_SERVICE));
            payments[i] = (trial==null?playResolved(round, CONTRACT_TRIAL_SERVICE):asOutcome(trial)).settlement();
            var result = trial==null?round.result().orElseThrow():trial.result();
            var tricks = trial==null?round.history():trial.history();
            (i == 0 ? stayRisk : upgradeRisk).record(MainSuitRisk.collapsed(result, tricks), result);
            if(result.teamPoints()<=result.contract().points()-10)rawBackruns[i]++;
            if (insured.isPresent()) {
              var suit = i == 0 ? Suit.valueOf(history.get(history.size() - 1).trump().name())
                  : insured.get().suit();
              (i == 0 ? covered : exposed).add(TrumpInsuranceComparison.audit(
                  result, tricks, suit, plans.get(i), kept.get(i)));
              if (i == 1) outside.add(TrumpInsuranceComparison.sampleOutside(pool, result, insured.get()));
            }
          }
        }
        if(memo!=null&&memo.sharedRisk()&&memo.riskExpired())
          return new RebidConfirmation(false,oldPayments.size(),Double.NEGATIVE_INFINITY);
        oldPayments.add(payments[0]);
        newPayments.add(payments[1]);
        if(memo!=null)memo.riskPair();
      }
    }
    double lower = PairedSettlementComparison.lowerGainBound(oldPayments, newPayments);
    boolean acceptableTail = (insured.isPresent()
        ? noEvidenceOfExtraCollapse(covered, exposed) : !upgradeRisk.needsConfirmationOver(stayRisk))
        && (!NoTrumpRebidRisk.doubleBlockerExposure(seen,upgrade)||rawBackruns[1]<=rawBackruns[0]);
    if (insured.isPresent()) {
      var log = java.util.logging.Logger.getLogger("mighty.ai.contract");
      log.fine(() -> "TRUMP_INSURANCE " + history.get(history.size() - 1) + " -> "
          + upgrade.contract() + " main=" + insured.get().suit()
          + " paired=" + oldPayments.size() + " lowerGain=" + lower
          + " suited=" + insuranceTotals(covered) + " nt=" + insuranceTotals(exposed)
          + " concentrated:" + outside.stream().filter(TrumpInsuranceComparison.OutsideShape::concentrated).count()
          + " topWithFriend:" + outside.stream().filter(TrumpInsuranceComparison.OutsideShape::topWithFriend).count()
          + " acceptableTail=" + acceptableTail);
    }
    if(memo!=null)java.util.logging.Logger.getLogger("mighty.ai.contract").fine(() ->
        "E04 risk result="+(!acceptableTail?"extra-tail":lower<=0?"lower-not-positive":"accepted")
            +" pairs="+oldPayments.size()+" lower="+lower);
    return new RebidConfirmation(lower > 0 && acceptableTail,
        oldPayments.size(), lower);
  }


  private static List<List<Card>> plansKept(List<Card> seen, PreparationPlan stay, PreparationPlan upgrade) {
    return List.of(stay, upgrade).stream()
        .map(plan -> seen.stream().filter(c -> !plan.discarded().contains(c)).toList()).toList();
  }

  private static String insuranceTotals(List<TrumpInsuranceComparison.Outcome> outcomes) {
    return "mainLost:" + outcomes.stream().filter(TrumpInsuranceComparison.Outcome::mainInterrupted).count()
        + ",plannedYield:" + outcomes.stream().filter(TrumpInsuranceComparison.Outcome::plannedYield).count()
        + ",recoveredMain:" + outcomes.stream().filter(TrumpInsuranceComparison.Outcome::recoveredMain).count()
        + ",severe:" + outcomes.stream().filter(TrumpInsuranceComparison.Outcome::severe).count()
        + ",friendDiscard:" + outcomes.stream().filter(TrumpInsuranceComparison.Outcome::friendEnabledDiscard).count()
        + ",sidePointsLost:" + outcomes.stream().mapToInt(TrumpInsuranceComparison.Outcome::lostSidePoints).sum();
  }

  static boolean noEvidenceOfExtraCollapse(List<TrumpInsuranceComparison.Outcome> suited,
      List<TrumpInsuranceComparison.Outcome> noTrump) {
    if (suited.size() != noTrump.size() || suited.isEmpty()) return false;
    var oldFailures = suited.stream().map(o -> o.severe() ? 1 : 0).toList();
    var newFailures = noTrump.stream().map(o -> o.severe() ? 1 : 0).toList();
    // Judge excess severe losses as paired events; both avoided and additional
    // collapses count. Recovered concessions belong only in the chip result.
    return !PairedSettlementComparison.hasClearGain(oldFailures, newFailures);
  }
  public record Outcome(
      int settlement, boolean succeeded, int nominal, Optional<Boolean> gameEnds) {
    public Outcome(int settlement, boolean succeeded) {
      this(settlement, succeeded, settlement, Optional.empty());
    }
  }

  public record Report(
      int samples,
      double nominalMean,
      OptionalDouble actualMean,
      int successes,
      int knownLedgerSamples,
      OptionalDouble endingRate,
      OptionalDouble successfulEndingRate,
      int worstSettlement) {}

  /** 기존과 같은 배분·실행 정책의 표본을 요약합니다. 내부 통제 모델의 달성률과 다릅니다. */
  public Report report(
      Bid current, List<Card> seen, PreparationPlan plan, List<PublicBid> auction) {
    var samples = preparedSamples(current, seen, plan, auction, KNOWN_KITTY_SAMPLES);
    int known = (int) samples.stream().filter(o -> o.gameEnds().isPresent()).count();
    int ended = (int) samples.stream().filter(o -> o.gameEnds().orElse(false)).count();
    int successfulEnds =
        (int)
            samples.stream()
                .filter(o -> o.succeeded() && o.settlement() >= 0 && o.gameEnds().orElse(false))
                .count();
    return new Report(
        samples.size(),
        samples.stream().mapToInt(Outcome::nominal).average().orElseThrow(),
        known == samples.size()
            ? samples.stream().mapToInt(Outcome::settlement).average()
            : OptionalDouble.empty(),
        (int) samples.stream().filter(Outcome::succeeded).count(),
        known,
        known == samples.size()
            ? OptionalDouble.of((double) ended / known)
            : OptionalDouble.empty(),
        known == samples.size()
            ? OptionalDouble.of((double) successfulEnds / known)
            : OptionalDouble.empty(),
        samples.stream().mapToInt(Outcome::settlement).min().orElseThrow());
  }


  /**
   * Compare one extra same-contract plan on blind, paired draws. The lottery
   * drawn by the outer auction is deliberately not an input to plan selection.
   */
  public PreparationPlan compareMidToss(List<Bid> history, List<Card> seen, List<PublicBid> auction,
      PreparationPlan base, PreparationPlan toss, boolean quick) {
    if (history.isEmpty() || !base.contract().equals(toss.contract()) || !toss.requestsMidToss())
      return base;
    var key = new MidTossKey(List.copyOf(history), List.copyOf(seen), List.copyOf(auction), base, toss,
        ChipEvaluation.cacheKey(), quick, EvaluationOptions.snapshot());
    var cached = MID_TOSS_CACHE.get(key);
    if (cached != null) return cached;
    if (MID_TOSS_CACHE.size() > 256) MID_TOSS_CACHE.clear();
    var deadline = nanoTime.getAsLong() + (quick ? 350_000_000L : CHOICE_BUDGET_NANOS);
    var unseen = DeckFactory.create().stream().filter(c -> !seen.contains(c)).toList();
    var posterior = AuctionPosteriorDeals.forPublicAuction(unseen, auction);
    if (posterior.isEmpty()) return base;
    var random = new Random(0x5737101L ^ seen.stream().map(Card::toCode).sorted().toList().hashCode());
    var old = new ArrayList<Integer>();
    var next = new ArrayList<Integer>();
    int oldBackruns = 0, nextBackruns = 0;
    try (var noContinuation = ChipEvaluation.roundOnly();
         var virtual = ChipEvaluation.synthetic()) {
      for (int i = 0; i < 8; i++) {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException();
        if (nanoTime.getAsLong() >= deadline) return base;
        if (i == 4 && (nextBackruns > oldBackruns
            || next.stream().mapToInt(Integer::intValue).sum()
                <= old.stream().mapToInt(Integer::intValue).sum())) {
          MID_TOSS_CACHE.putIfAbsent(key, base);
          return base;
        }
        // Keep innocent and concealed bids possible. Never condition on friend identity.
        List<Card> pool;
        if (i % 2 == 0) {
          var shuffled = new ArrayList<>(unseen);
          Collections.shuffle(shuffled, random);
          pool = shuffled;
        } else pool = posterior.get().next(random);
        for (var plan : List.of(base, toss)) {
          if (nanoTime.getAsLong() >= deadline) return base;
          var round = createRound(seen.subList(0, 10), history.get(0), seen.subList(10, 13), pool, auction);
          for (int h = 1; h < history.size(); h++) {
            if (!history.get(h).equals(round.contract())) round.reviseContract(DECLARER, history.get(h));
          }
          round.takeKitty(DECLARER);
          try (var draw = ChipEvaluation.withDraw(pool, i)) {
            applyPreparation(round, plan);
            // Screen with the bounded contract policy. Only if worth pursuing,
            // require an independent batch using actual play, not the cheap trial.
            var service = i < 4 ? CONTRACT_TRIAL_SERVICE : ROUND_SERVICE;
            while (round.phase() != GamePhase.FINISHED) {
              if (Thread.currentThread().isInterrupted()) throw new CancellationException();
              if (nanoTime.getAsLong() >= deadline) return base;
              service.advance(round);
            }
            var result = round.result().orElseThrow();
            var value = ChipEvaluation.score(result, plan.friend() == SpecialFriend.NONE, DECLARER);
            boolean backrun = result.teamPoints() <= result.contract().points() - 10;
            if (plan == base) { old.add(value); if (backrun) oldBackruns++; }
            else { next.add(value); if (backrun) nextBackruns++; }
          }
        }
      }
    }
    if (nanoTime.getAsLong() >= deadline) return base;
    var selected = nextBackruns <= oldBackruns
        && PairedSettlementComparison.hasClearGain(old.subList(4, 8), next.subList(4, 8))
        && Collections.min(next.subList(4, 8)) >= Collections.min(old.subList(4, 8)) ? toss : base;
    MID_TOSS_CACHE.putIfAbsent(key, selected);
    return selected;
  }

  // Require a paired majority among changed outcomes, no lost success count,
  // and positive net chips. Worst loss and backruns are checked by the caller.
  static boolean acceptsHonor(List<Integer> base, List<Integer> entry) {
    if (base.size()!=8 || entry.size()!=8) return false;
    int wins=0, losses=0, gain=0;
    for (int i=0;i<base.size();i++) {
      int a=base.get(i), b=entry.get(i);
      if (b>a) wins++;
      if (b<a) losses++;
      gain+=b-a;
    }
    return wins>=2 && wins>losses && gain>0;
  }

  private static final Map<FriendEntryKey, PreparationPlan> FRIEND_ENTRY_CACHE = new ConcurrentHashMap<>();

  /** Compare ordinary entry plans only at the chosen contract; an incomplete trial keeps base. */
  public PreparationPlan compareFriendEntries(List<Bid> history, List<Card> seen, List<PublicBid> auction,
      PreparationPlan base, List<PreparationPlan> alternatives, boolean quick) {
    return priceEntries(history,seen,auction,base,alternatives,quick,false);
  }

  public PreparationPlan compareRetainedHonor(List<Bid> history, List<Card> seen,
      List<PublicBid> auction, PreparationPlan base, PreparationPlan entry, boolean quick) {
    if (base.friend() != SpecialFriend.FIRST_TRICK || history.isEmpty()
        || !entry.contract().equals(history.get(history.size()-1))
        || !entry.contract().equals(new Bid(16,Trump.NO_TRUMP))
        || base.contract().trump()!=Trump.NO_TRUMP || base.contract().points()<16 || base.contract().points()>17
        || !(entry.friend() instanceof CardFriend) || !entry.exactFriend()) return base;
    return priceEntries(history,seen,auction,base,List.of(entry),quick,true);
  }

  private record HonorOutcome(int chips, boolean success, boolean backrun) {}

  // Bound concurrency across simultaneous auctions. Never queue old work after a timeout.
  private static final class HonorWorkers {
    static final int SIZE = Math.max(1, Math.min(8, Runtime.getRuntime().availableProcessors()-1));
    static final ThreadPoolExecutor POOL = new ThreadPoolExecutor(SIZE, SIZE, 30,
        TimeUnit.SECONDS, new ArrayBlockingQueue<>(24), task -> {
          var thread = new Thread(null, task, "mighty-honor", 0, false);
          thread.setDaemon(true);
          return thread;
        });
    static { POOL.allowCoreThreadTimeOut(true); }
  }

  private boolean honorBatch(List<Card> seen, List<Bid> history, List<PublicBid> auction,
      List<PreparationPlan> plans, List<Card> unseen, Random rng, int draws, long deadline,
      List<List<Integer>> scores, int[] successes, int[] backruns) {
    var frame = ChipEvaluation.current();
    var tasks = new ArrayList<Future<HonorOutcome>>();
    try {
      for (int n=0;n<draws;n++) {
        var pool = new ArrayList<>(unseen);
        Collections.shuffle(pool,rng);
        for (var plan : plans) {
          if (Thread.currentThread().isInterrupted()) throw new CancellationException();
          if (nanoTime.getAsLong() >= deadline) return false;
          tasks.add(HonorWorkers.POOL.submit(() -> {
            try (var ledger = ChipEvaluation.bind(frame)) {
              if (Thread.currentThread().isInterrupted() || nanoTime.getAsLong()>=deadline) return null;
              var round = createRound(seen.subList(0,10),history.get(0),seen.subList(10,13),
                  new ArrayList<>(pool),auction);
              for (int h=1;h<history.size();h++)
                if (!history.get(h).equals(round.contract())) round.reviseContract(DECLARER,history.get(h));
              round.takeKitty(DECLARER);
              resolvePreparation(round,plan);
              while (round.phase()!=GamePhase.FINISHED) {
                if (Thread.currentThread().isInterrupted() || nanoTime.getAsLong()>=deadline) return null;
                CONTRACT_TRIAL_SERVICE.advance(round);
              }
              var r=round.result().orElseThrow();
              return new HonorOutcome(ChipEvaluation.score(r,false,DECLARER),r.succeeded(),
                  r.teamPoints()<=r.contract().points()-10);
            }
          }));
        }
      }
      for (int n=0;n<tasks.size();n++) {
        HonorOutcome outcome;
        while (true) {
          long remaining = deadline - nanoTime.getAsLong();
          if (remaining <= 0) return false;
          try {
            outcome = tasks.get(n).get(remaining, TimeUnit.NANOSECONDS);
            break;
          } catch (TimeoutException expired) {
            // Recheck the injected clock, which may be frozen in research.
          }
        }
        if (outcome==null || nanoTime.getAsLong()>=deadline) return false;
        int i=n%2;
        scores.get(i).add(outcome.chips());
        if (outcome.success()) successes[i]++;
        if (outcome.backrun()) backruns[i]++;
      }
      return true;
    } catch (RejectedExecutionException ex) {
      return false;
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
      throw new CancellationException();
    } catch (ExecutionException ex) {
      throw new CompletionException(ex.getCause());
    } finally {
      for (var task:tasks) if (!task.isDone()) task.cancel(true);
      HonorWorkers.POOL.purge();
    }
  }

  private PreparationPlan priceEntries(List<Bid> history, List<Card> seen, List<PublicBid> auction,
      PreparationPlan base, List<PreparationPlan> alternatives, boolean quick, boolean pairedHonor) {
    if (alternatives.isEmpty()) return base;
    var trace = java.util.logging.Logger.getLogger("mighty.ai.contract");
    var label = pairedHonor ? "D13-R" : "D06";
    var key = new FriendEntryKey(List.copyOf(history), List.copyOf(seen), List.copyOf(auction),
        base, List.copyOf(alternatives), ChipEvaluation.cacheKey(), quick, EvaluationOptions.snapshot());
    var cached = pairedHonor ? null : FRIEND_ENTRY_CACHE.get(key);
    if (cached != null) return cached;
    if (FRIEND_ENTRY_CACHE.size() > 256) FRIEND_ENTRY_CACHE.clear();
    long deadline = nanoTime.getAsLong() + (quick ? 120_000_000L : CHOICE_BUDGET_NANOS);
    var plans = new ArrayList<PreparationPlan>();
    plans.add(base);
    plans.addAll(alternatives);
    var unseen = DeckFactory.create().stream().filter(c -> !seen.contains(c)).toList();
    var rng = new Random(0x31a36L ^ seen.stream().map(Card::toCode).sorted().toList().hashCode());
    List<List<Integer>> scores = plans.stream().map(p -> (List<Integer>) new ArrayList<Integer>()).toList();
    int[] backruns = new int[plans.size()];
    int[] successes = new int[plans.size()];
    var resolved = new ResolvedPreparation[plans.size()];
    int finalist = -1;
    try (var roundOnly = ChipEvaluation.roundOnly(); var synthetic = ChipEvaluation.synthetic()) {
      for (int sample = 0; sample < 12; sample++) {
        if (sample == 4) {
          for (int i = 1; i < scores.size(); i++) {
            int a = scores.get(i).stream().mapToInt(Integer::intValue).sum();
            int b = scores.get(0).stream().mapToInt(Integer::intValue).sum();
            if (a > b && backruns[i] <= backruns[0]
                && (finalist < 0 || a > scores.get(finalist).stream().mapToInt(Integer::intValue).sum())) {
              finalist = i;
            }
          }
          if (finalist < 0) {
            trace.fine(() -> label + " screen kept base; paired scores=" + scores);
            if (!pairedHonor) FRIEND_ENTRY_CACHE.putIfAbsent(key, base);
            return base;
          }
          for (var score : scores) score.clear();
          Arrays.fill(backruns, 0);
          Arrays.fill(successes, 0);
        }
        if (pairedHonor && quick) {
          int draws = sample==0 ? 4 : 8;
          if (!honorBatch(seen,history,auction,plans,unseen,rng,draws,deadline,scores,successes,backruns))
            return base;
          sample+=draws-1;
          continue;
        }
        var pool = new ArrayList<>(unseen);
        Collections.shuffle(pool, rng);
        try (var draw = ChipEvaluation.withDraw(pool, sample)) {
          for (int i = 0; i < plans.size(); i++) {
            if (sample >= 4 && i != 0 && i != finalist) continue;
            if (Thread.currentThread().isInterrupted()) throw new CancellationException();
            if (nanoTime.getAsLong() >= deadline) {
              trace.fine(() -> label + " incomplete comparison; keeping existing plan");
              return base;
            }
            var round = createRound(seen.subList(0, 10), history.get(0), seen.subList(10, 13), pool, auction);
            for (int h = 1; h < history.size(); h++) {
              if (!history.get(h).equals(round.contract())) round.reviseContract(DECLARER, history.get(h));
            }
            round.takeKitty(DECLARER);
            if (resolved[i] == null) resolved[i] = resolvePreparation(round, plans.get(i));
            else applyPreparation(round, resolved[i]);
            // Only D13-R uses a fresh fast holdout. Legacy D06/D13 still confirm live.
            var service = pairedHonor || sample < 4 ? CONTRACT_TRIAL_SERVICE : ROUND_SERVICE;
            while (round.phase() != GamePhase.FINISHED) {
              if (Thread.currentThread().isInterrupted()) throw new CancellationException();
              if (nanoTime.getAsLong() >= deadline) {
                trace.fine(() -> label + " incomplete comparison; keeping existing plan");
                return base;
              }
              service.advance(round);
            }
            var result = round.result().orElseThrow();
            if (result.succeeded()) successes[i]++;
            scores.get(i).add(ChipEvaluation.score(result, plans.get(i).friend() == SpecialFriend.NONE, DECLARER));
            if (result.teamPoints() <= result.contract().points() - 10) backruns[i]++;
          }
        }
      }
    }
    if (nanoTime.getAsLong() >= deadline) {
      trace.fine(() -> label + " comparison exceeded its limit; keeping existing plan");
      return base;
    }
    var decision = backruns[finalist] <= backruns[0]
        && (pairedHonor ? successes[finalist] >= successes[0] && acceptsHonor(scores.get(0), scores.get(finalist))
            : PairedSettlementComparison.hasClearGain(scores.get(0), scores.get(finalist)))
        && Collections.min(scores.get(finalist)) >= Collections.min(scores.get(0))
        ? plans.get(finalist) : base;
    trace.fine(() -> label + " confirmed " + (decision == base ? "baseline" : "challenger")
        + "; paired scores=" + scores + " backruns=" + Arrays.toString(backruns));
    if (!pairedHonor) FRIEND_ENTRY_CACHE.putIfAbsent(key, decision);
    return decision;
  }

  private record FriendEntryKey(List<Bid> history, List<Card> seen, List<PublicBid> auction,
      PreparationPlan baseline, List<PreparationPlan> alternatives, ChipEvaluation.Frame ledger,
      boolean quick, Map<String, String> options) {}
  private record MidTossKey(List<Bid> history, List<Card> seen, List<PublicBid> auction,
      PreparationPlan base, PreparationPlan challenger, ChipEvaluation.Frame scoring, boolean quick, Map<String, String> options) {}

  private static final Map<MidTossKey, PreparationPlan> MID_TOSS_CACHE = new ConcurrentHashMap<>();

  public record ResolvedPreparation(
      List<Bid> beforeDiscard,
      List<Card> discarded,
      List<Bid> afterDiscard,
      FriendSelection friend,
      Optional<mighty.model.StandardCard> openingLead,
      Optional<mighty.model.StandardCard> secondLead,
      Optional<mighty.model.Suit> lateTossMain) {
    public ResolvedPreparation(List<Bid> beforeDiscard, List<Card> discarded,
        List<Bid> afterDiscard, FriendSelection friend) {
      this(beforeDiscard, discarded, afterDiscard, friend, Optional.empty(), Optional.empty(), Optional.empty());
    }
  }

  private record PreparedEvaluationKey(
      Bid current,
      List<Card> kept,
      Bid selected,
      FriendSelection friend,
      Optional<mighty.model.StandardCard> openingLead,
      Optional<mighty.model.StandardCard> secondLead,
      Set<Card> discarded,
      Optional<mighty.model.Suit> tossSuit,
      List<PublicBid> auction,
      int samples,
      boolean contractTrial,
      ChipEvaluation.Frame scoring, boolean exactFriend,
      Optional<mighty.model.Suit> publicReturn, Map<String, String> options) {}

  public Score evaluate(
      Bid current, List<Card> seen, PreparationPlan preparation, List<PublicBid> auction) {
    return preparedScore(current, seen, preparation, auction, KNOWN_KITTY_SAMPLES);
  }

  public double confirmedMean(Bid current, List<Card> seen, PreparationPlan preparation) {
    return preparedScore(current, seen, preparation, List.of(), CONFIRM_KNOWN_KITTY_SAMPLES).mean();
  }

  /** 종료 근거와 손실을 함께 비교합니다. 다음 판의 수익을 추정한 값은 아닙니다. */
  public boolean prefers(
      Bid current,
      List<Card> seen,
      PreparationPlan candidate,
      PreparationPlan baseline,
      List<PublicBid> auction) {
    double gain = compare(current, seen, candidate, baseline, auction);
    if (ChipEvaluation.current() == null) return gain > 0;
    var left = preparedSamples(current, seen, baseline, auction, CONFIRM_KNOWN_KITTY_SAMPLES);
    var right = preparedSamples(current, seen, candidate, auction, CONFIRM_KNOWN_KITTY_SAMPLES);
    if (prefersEnding(right, left)) return true;
    if (prefersEnding(left, right)) return false;
    return gain > 0;
  }

  /** 정산 후 초기 잔고를 넘기는 종료만 수익 확정으로 취급한다. */
  static boolean securesProfit(int balance, List<Outcome> candidate, List<Outcome> baseline) {
    if (candidate.stream().noneMatch(o -> o.gameEnds().orElse(false))) return false;
    return prefersEnding(profitableEnds(balance, candidate), profitableEnds(balance, baseline));
  }

  private static List<Outcome> profitableEnds(int balance, List<Outcome> samples) {
    return samples.stream().map(o -> new Outcome(o.settlement(), o.succeeded(), o.nominal(),
        o.gameEnds().map(end -> end && balance + o.settlement() > 40))).toList();
  }

  static boolean prefersEnding(List<Outcome> candidate, List<Outcome> baseline) {
    if (candidate.size() != baseline.size()
        || candidate.size() < 2
        || candidate.stream().anyMatch(o -> o.gameEnds().isEmpty())
        || baseline.stream().anyMatch(o -> o.gameEnds().isEmpty())) return false;
    var ends =
        candidate.stream()
            .map(o -> o.succeeded() && o.settlement() >= 0 && o.gameEnds().orElseThrow() ? 1 : 0)
            .toList();
    var before =
        baseline.stream()
            .map(o -> o.succeeded() && o.settlement() >= 0 && o.gameEnds().orElseThrow() ? 1 : 0)
            .toList();
    // 희박한 종료 한 번은 수익을 뒤집는 이유가 아닙니다. 과반 종료와 우위를 따로 확인합니다.
    boolean established =
        PairedSettlementComparison.lowerGainBound(Collections.nCopies(ends.size(), 0), ends) > 0.5
            && PairedSettlementComparison.hasClearGain(before, ends);
    long losses = candidate.stream().filter(o -> o.settlement() < 0).count();
    long oldLosses = baseline.stream().filter(o -> o.settlement() < 0).count();
    int worst = Math.min(0, candidate.stream().mapToInt(Outcome::settlement).min().orElseThrow());
    int oldWorst = Math.min(0, baseline.stream().mapToInt(Outcome::settlement).min().orElseThrow());
    return established && losses <= oldLosses && worst >= oldWorst;
  }

  /** 같은 배분의 정산 차가 불확실할 때만 128판으로 확대합니다. */
  public double compare(
      Bid current, List<Card> seen, PreparationPlan candidate, PreparationPlan baseline) {
    return compare(current, seen, candidate, baseline, List.of());
  }

  public double compare(
      Bid current,
      List<Card> seen,
      PreparationPlan candidate,
      PreparationPlan baseline,
      List<PublicBid> auction) {
    return compare(current, seen, candidate, baseline, auction, false);
  }

  /** 공약끼리 비교할 때 같은 배분을 정상 정산하고, 카드 선택 안의 재탐색은 생략합니다. */
  public double compareContracts(
      Bid current, List<Card> seen, PreparationPlan candidate, PreparationPlan baseline,
      List<PublicBid> auction) {
    if (baseline.contract().equals(current) && (TrumpInsuranceComparison.applies(current, candidate.contract())
            || NoTrumpRebidRisk.requiresOrdinaryRaiseConfirmation(current, seen, candidate))
        && NoTrumpRebidRisk.requiresPreparedConfirmation(current, seen, candidate)) {
      var unseen = DeckFactory.create().stream().filter(c -> !seen.contains(c)).toList();
      var key = seen.stream().map(Card::toCode).sorted().toList().toString();
      var confirmation = confirmRiskyUpgrade(List.of(current), seen, unseen, auction, baseline, candidate, key);
      return confirmation.accepted() ? confirmation.lowerBound() : Double.NEGATIVE_INFINITY;
    }
    return compare(current, seen, candidate, baseline, auction, true);
  }

  private double compare(
      Bid current, List<Card> seen, PreparationPlan candidate, PreparationPlan baseline,
      List<PublicBid> auction, boolean contractTrial) {
    var left = preparedSamples(current, seen, candidate, auction, KNOWN_KITTY_SAMPLES, contractTrial);
    var right = preparedSamples(current, seen, baseline, auction, KNOWN_KITTY_SAMPLES, contractTrial);
    var differences =
        java.util.stream.IntStream.range(0, left.size())
            .map(i -> left.get(i).settlement() - right.get(i).settlement())
            .boxed()
            .toList();
    double difference = differences.stream().mapToInt(Integer::intValue).average().orElseThrow();
    if (needsConfirmation(differences)) {
      var confirmedLeft = preparedSamples(current, seen, candidate, auction, CONFIRM_KNOWN_KITTY_SAMPLES, contractTrial);
      var confirmedRight = preparedSamples(current, seen, baseline, auction, CONFIRM_KNOWN_KITTY_SAMPLES, contractTrial);
      return confirmedLeft.stream().mapToInt(Outcome::settlement).average().orElseThrow()
          - confirmedRight.stream().mapToInt(Outcome::settlement).average().orElseThrow();
    }
    return difference;
  }

  static boolean needsConfirmation(List<Integer> differences) {
    if (differences.size() < 2) {
      return true;
    }
    double mean = differences.stream().mapToInt(Integer::intValue).average().orElseThrow();
    double squares = differences.stream().mapToDouble(x -> (x - mean) * (x - mean)).sum();
    double standardError = Math.sqrt(squares / (differences.size() - 1) / differences.size());
    // 기존 4점 근접 비교도 유지하되, 변동이 큰 32판의 95% 구간(t≈2.04)도 봅니다.
    return Math.abs(mean) <= Math.max(4, 2.04 * standardError);
  }

  private Score preparedScore(
      Bid current,
      List<Card> seen,
      PreparationPlan preparation,
      List<PublicBid> auction,
      int samples) {
    var outcomes = preparedSamples(current, seen, preparation, auction, samples);
    return new Score(
        outcomes.stream().mapToInt(Outcome::settlement).average().orElseThrow(),
        (int) outcomes.stream().filter(Outcome::succeeded).count());
  }

  private List<Outcome> preparedSamples(
      Bid current,
      List<Card> seen,
      PreparationPlan preparation,
      List<PublicBid> auction,
      int samples) {
    return preparedSamples(current, seen, preparation, auction, samples, false);
  }

  List<Outcome> preparedSamples(
      Bid current, List<Card> seen, PreparationPlan preparation, List<PublicBid> auction,
      int samples, boolean contractTrial) {
    List<Card> kept =
        DeckFactory.create().stream()
            .filter(seen::contains)
            .filter(card -> !preparation.discarded().contains(card))
            .toList();
    var key =
        new PreparedEvaluationKey(
            current,
            kept,
            preparation.contract(),
            preparation.friend(),
            preparation.openingLead(),
            preparation.secondLead(),
            Set.copyOf(preparation.discarded()),
            preparation.lateTossMain(),
            List.copyOf(auction),
            samples,
            contractTrial,
            ChipEvaluation.cacheKey(), preparation.exactFriend(), preparation.publicReturn(), EvaluationOptions.snapshot());
    if (PREPARED_CACHE.size() > 512) {
      PREPARED_CACHE.clear();
    }
    var cached = PREPARED_CACHE.get(key);
    if (cached != null) return cached;
    List<Card> unseen = DeckFactory.create().stream().filter(card -> !seen.contains(card)).toList();
    String seenKey = seen.stream().map(Card::toCode).sorted().toList().toString();
    Random random = new Random(seenKey.hashCode());
    List<Outcome> outcomes = new ArrayList<>();
    for (int sample = 0; sample < samples; sample++) {
      if (Thread.currentThread().isInterrupted()) throw new CancellationException();
      List<Card> opponents = new ArrayList<>(unseen);
      Collections.shuffle(opponents, random);
      RoundState round =
          createRound(kept, current, preparation.discarded(), opponents, key.auction());
      round.takeKitty(DECLARER);
      try (var seats = ChipEvaluation.synthetic();
          var allocation = ChipEvaluation.withDraw(opponents, seenKey)) {
        applyPreparation(round, preparation);
        outcomes.add(playResolved(round, contractTrial ? CONTRACT_TRIAL_SERVICE : ROUND_SERVICE));
      }
    }
    var completed = List.copyOf(outcomes);
    var previous = PREPARED_CACHE.putIfAbsent(key, completed);
    return previous == null ? completed : previous;
  }

  /** Play one B08 conversion-pair arm without nesting live play searches. */
  public static Outcome playPreparedConversionTrial(RoundState round, PreparationPlan preparation) {
    applyPreparation(round, preparation);
    return playResolved(round, CONTRACT_TRIAL_SERVICE);
  }

  public static Outcome playPrepared(RoundState round, PreparationPlan preparation) {
    applyPreparation(round, preparation);
    return playResolved(round);
  }

  /** 비교 대상이 특정 프렌드가 아니면 실제 준비 정책이 최종 공약과 프렌드를 확정합니다. */
  public static ResolvedPreparation resolvePreparation(
      RoundState round, PreparationPlan preparation) {
    int first = round.contractHistory().size();
    discard(round, preparation);
    int middle = round.contractHistory().size();
    if (preparation.exactFriend() || preparation.openingLead().isPresent()
        || preparation.contract().trump() == Trump.NO_TRUMP) {
      for (var declaration : PreparationDeclarations.declarationSequence(
          round.friendView(DECLARER), round.contractHistory().get(0), round.contractHistory(), preparation)) {
        round.reviseContract(DECLARER, declaration);
      }
      round.chooseFriend(DECLARER, preparation.friend());
      preparation.openingLead().ifPresent(
          card -> round.planOpeningLeads(DECLARER, card, preparation.secondLead(), preparation.lateTossMain()));
    } else {
      ROUND_PREPARATION.choosePreparedFriend(
          round, preparation.contract(), bid -> round.reviseContract(DECLARER, bid),
          friend -> round.chooseFriend(DECLARER, friend));
    }
    var history = round.contractHistory();
    return new ResolvedPreparation(
        List.copyOf(history.subList(first, middle)), preparation.discarded(),
        List.copyOf(history.subList(middle, history.size())),
            round.friendSelection().orElseThrow(), preparation.openingLead(), preparation.secondLead(),
            preparation.lateTossMain());
  }

  public static Outcome playPrepared(RoundState round, ResolvedPreparation preparation) {
    applyPreparation(round, preparation);
    return playResolved(round);
  }

  public static double scorePreparedBid(RoundState round, ResolvedPreparation preparation) {
    applyPreparation(round, preparation);
    boolean solo = round.friendSelection().orElseThrow() == SpecialFriend.NONE;
    return ChipEvaluation.bidScore(ROUND_SERVICE.playToEnd(round), solo, DECLARER);
  }

  public static void applyPreparation(RoundState round, ResolvedPreparation preparation) {
    for (var bid : preparation.beforeDiscard()) round.reviseContract(DECLARER, bid);
    round.discard(DECLARER, preparation.discarded());
    for (var bid : preparation.afterDiscard()) round.reviseContract(DECLARER, bid);
    round.chooseFriend(DECLARER, preparation.friend());
    preparation.openingLead().ifPresent(
        card -> round.planOpeningLeads(DECLARER, card, preparation.secondLead(), preparation.lateTossMain()));
  }

  private static PreparationReplayMemo.Replay completeReplay(RoundState round, RoundService service) {
    service.playToEnd(round);
    return PreparationReplayMemo.Replay.of(round);
  }

  private static Outcome asOutcome(PreparationReplayMemo.Replay trial) {
    var p=trial.chips();
    return new Outcome(p.immediate(),trial.result().succeeded(),p.nominal(),p.gameEnds());
  }

  private static Outcome playResolved(RoundState round) {
    return playResolved(round, ROUND_SERVICE);
  }

  private static Outcome playResolved(RoundState round, RoundService service) {
    boolean declaredSolo = round.friendSelection().orElseThrow() == SpecialFriend.NONE;
    RoundResult result = service.playToEnd(round);
    var projection = ChipEvaluation.projection(result, declaredSolo, DECLARER);
    return new Outcome(
        projection.immediate(), result.succeeded(), projection.nominal(), projection.gameEnds());
  }

  public static void applyPreparation(RoundState round, PreparationPlan preparation) {
    var actor = round.declarer();
    discard(round, preparation);
    var history = round.contractHistory();
    for (var bid :
        PreparationDeclarations.declarationSequence(
            round.friendView(actor),
            history.get(0),
            history,
            preparation)) {
      round.reviseContract(actor, bid);
    }
    round.chooseFriend(actor, preparation.friend());
    preparation.openingLead().ifPresent(
        card -> round.planOpeningLeads(actor, card, preparation.secondLead(), preparation.lateTossMain()));
  }

  private static void discard(RoundState round, PreparationPlan preparation) {
    RoundPreparation.applyDiscardPlan(
        round,
        preparation,
        bid -> round.reviseContract(round.declarer(), bid),
        cards -> round.discard(round.declarer(), cards));
  }

  public static RoundState createRound(
      List<Card> own, Bid contract, List<Card> kitty, List<Card> opponentPool) {
    return createRound(own, contract, kitty, opponentPool, List.of());
  }

  public static RoundState createRound(
      List<Card> own,
      Bid contract,
      List<Card> kitty,
      List<Card> opponentPool,
      List<PublicBid> auction) {
    Map<Seat, List<Card>> hands = new HashMap<>();
    hands.put(DECLARER, own);
    for (int index = 1; index < SEATS.size(); index++) {
      int start = (index - 1) * 10;
      hands.put(SEATS.get(index), List.copyOf(opponentPool.subList(start, start + 10)));
    }
    return RoundState.start(ORDER, new BiddingResult(DECLARER, contract), hands, kitty, auction);
  }
}
