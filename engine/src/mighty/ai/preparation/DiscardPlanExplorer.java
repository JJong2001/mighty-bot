package mighty.ai.preparation;

import mighty.ai.PersonalStrategyDefaults;

import java.util.*;
import mighty.ai.bidding.BiddingHand;
import mighty.ai.planning.SuitFriendPlan;
import mighty.ai.planning.NoTrumpSoloPlan;
import mighty.ai.planning.SideSupport;
import mighty.ai.planning.MightyDrawPlan;
import mighty.ai.planning.MightySideResolution;
import mighty.ai.evaluation.NoTrumpRebidRisk;
import mighty.ai.planning.MightyDrawJokerPlan;
import mighty.ai.planning.NamedKingEntryPlan;
import mighty.ai.planning.SuitedReturnPressure;
import mighty.ai.planning.NoTrumpOpeningPlanner;
import mighty.ai.planning.NoTrumpOpeningPlan;
import mighty.ai.planning.distribution.NoTrumpDistributionEvaluator;
import mighty.game.GamePhase;
import mighty.game.TrickNumber;
import mighty.game.action.StandardPlay;
import mighty.game.rule.LegalActionContext;
import mighty.game.rule.LegalActions;
import mighty.game.bidding.*;
import mighty.game.friend.*;
import mighty.game.observation.DiscardView;
import mighty.game.rule.Rules;
import mighty.model.*;

/**
 * 버림과 첫 두 구의 비교 후보를 만든다. 반환 순서는 추천 순위가 아니다.
 */
final class DiscardPlanExplorer {

  static final String WEAK_NO_TRUMP_RUFF_ALTERNATIVE = "mighty.experimental.weakNoTrumpRuffAlternative";

  private final boolean prune;
  private final boolean contestedSideAlternatives;

  DiscardPlanExplorer() {
    this(true);
  }

  // 비교 실험에서 선별 전과 동일한 버림 대표안을 복원한다.
  DiscardPlanExplorer(boolean prune) {
    this(prune, true);
  }

  DiscardPlanExplorer(boolean prune, boolean contestedSideAlternatives) {
    this.prune = prune;
    this.contestedSideAlternatives = contestedSideAlternatives;
  }

  enum Route {
    CONNECTED_ENTRY, MIGHTY_DRAW_JOKER, NAMED_ACE_PROMOTION, LONG_MAIN_FULL_RETURN, NAMED_KING_ENTRY, ONE_TRICK_SHEDDING, NO_TRUMP_TOSS,
    RUN, CONCEDE, CALL_TOP, FIRST_TRICK, SPECIAL, SIDE_ENTRY, CALL_JOKER, DEVELOP, LEAD_RUN, RECOVER, VOID, HANDOFF, TRUMP_RETURN, TWO_SUITS, JOKER_LOSS, DRAW_MIGHTY, MAIN_MIGHTY_INVITATION, MIGHTY_SIDE_RESOLUTION, FRIEND_RECOVERY, NAMED_ACE_DIRECT, NAMED_ACE_SIDE, NAMED_ACE_FIRST}

  record Purpose(Bid contract, Suit primary, Route route, Suit side, FriendSelection friend,
                 Set<Suit> cleared) {

  }

  record Candidate(Purpose purpose, PreparationPlan plan, boolean secondCallsJoker,
                   List<DiscardLine> lines, int support, int estimatedLosses, int buriedPoints,
                   int recoveryTops, int outsidePrimary, boolean requiresPairedRecovery) {

    Candidate(Purpose purpose, PreparationPlan plan, boolean secondCallsJoker,
        List<DiscardLine> lines, int support, int estimatedLosses, int buriedPoints,
        int recoveryTops, int outsidePrimary) {
      this(purpose,plan,secondCallsJoker,lines,support,estimatedLosses,buriedPoints,
          recoveryTops,outsidePrimary,false);
    }

    String describe() {
      var line = main(this);
      var details = plan + " estimatedLosses=" + estimatedLosses;
      if (!(plan.friend() instanceof CardFriend target) || line.tops() == line.size()) {
        return details;
      }
      var result = new StringBuilder(details);
      int turns = line.tops();
      if (purpose.route() == Route.TRUMP_RETURN) {
        turns++;
      }
      int specials = availableSpecials();
      for (int used = 0; used <= specials; used++) {
        result.append(" rounds=").append(turns + used)
            .append(' ').append(SuitExposure.after(line, target, turns + used));
      }
      return result.toString();
    }

    private int availableSpecials() {
      int held = 10 - lines.stream().mapToInt(DiscardLine::size).sum();
      return purpose.route() == Route.CONCEDE ? Math.max(0, held - 1) : held;
    }

    double residualRisk() {
      var line = main(this);
      if (!(plan.friend() instanceof CardFriend target) || line.tops() == line.size()) {
        return 0;
      }
      int turns = line.tops() + availableSpecials();
      if (purpose.route() == Route.TRUMP_RETURN) {
        turns++;
      }
      return SuitExposure.after(line, target, turns).possibleSurvival();
    }
  }

  List<Candidate> explore(DiscardView view, Bid awarded) {
    return explore(view, awarded, false);
  }

  List<Candidate> sampledCandidates(DiscardView view, Bid awarded) {
    return explore(view, awarded, true);
  }

  PreparationPlan sampled(DiscardView view, Bid awarded) {
    return sampled(view, sampledCandidates(view, awarded));
  }

  PreparationPlan sampled(DiscardView view, List<Candidate> options) {
    var order = preference(view);
    // A named ace can open the line, but the partner's return is not known.
    // Keep this route out of the unconfirmed fallback choice.
    var best = options.stream().filter(c -> !c.requiresPairedRecovery()).filter(c -> c.plan().publicReturn().isEmpty()).min(order)
        .orElseGet(() -> options.stream().min(order).orElseThrow());
    if (NoTrumpRebidRisk.requiresFastFallback(view.contract(), view.hand(), best.plan())
        || NoTrumpRebidRisk.requiresMidrangeConfirmation(view.contract(),view.hand(),best.plan()))
      best = options.stream().filter(c -> c.plan().contract().equals(view.contract()))
          .filter(c -> c.purpose().route() != Route.LONG_MAIN_FULL_RETURN)
          // This secondary risk fallback is still unpriced. Preserve the
          // existing route selection but never bypass paired proof for new
          // S06-R/D04-R2 competitors.
          .filter(c -> !NoTrumpFriendRecovery.isCandidate(c)
              && !NoTrumpNamedAceAlternatives.isCandidate(c))
          .min(order).orElse(best);
    // When the Mighty anchors the main suit, cash a side ace and call the
    // Joker on a low main card. Keep shedding available without that entry.
    if (best.plan().requestsOneTrickShedding()
        && main(best).suit() == Rules.mighty(best.plan().contract().trump()).suit()) {
      var shedding = best;
      best = options.stream()
          .filter(c -> c.purpose().route() == Route.SPECIAL)
          .filter(c -> c.purpose().primary() == shedding.purpose().primary())
          .filter(c -> c.plan().contract().equals(shedding.plan().contract()))
          .filter(c -> c.plan().friend().equals(shedding.plan().friend()))
          .filter(c -> c.plan().discarded().equals(shedding.plan().discarded()))
          .filter(c -> c.plan().openingLead().filter(card ->
              card.rank() == Rank.ACE && card.suit() != main(c).suit()).isPresent())
          .filter(c -> c.plan().secondLead().filter(main(c).low()::equals).isPresent())
          .findFirst().orElse(shedding);
    }
    if (best.plan().contract().equals(view.contract())
        && view.contract().trump()==Trump.NO_TRUMP) {
      var ordinary=best;
      best=options.stream()
          .filter(c->c.purpose().route()==Route.MIGHTY_SIDE_RESOLUTION)
          .filter(c->c.plan().contract().equals(ordinary.plan().contract()))
          .filter(c->c.plan().friend().equals(ordinary.plan().friend()))
          .filter(c->c.plan().discarded().equals(ordinary.plan().discarded()))
          .filter(c->c.estimatedLosses()<=ordinary.estimatedLosses())
          .min(order).orElse(best);
    }
    if (view.contract().trump() != Trump.NO_TRUMP || view.contract().points() != 15) {
      return best.plan();
    }
    var stay = options.stream().filter(c -> c.plan().contract().equals(view.contract()))
        .min(order).orElse(null);
    if (stay == null || main(stay).size() < 5 || stay.purpose().route() != Route.SPECIAL) {
      return best.plan();
    }
    var suit = options.stream().filter(c -> c.plan().contract().trump().matches(main(stay).suit())
        && c.plan().contract().points() < Bid.MAX_POINTS).min(order).orElse(null);
    if (suit == null || (best != stay && best != suit)
        || Math.abs(stay.estimatedLosses() - suit.estimatedLosses()) > 1) {
      return best.plan();
    }
    var plan = stay.plan();
    var kept = new ArrayList<>(view.hand());
    kept.removeAll(plan.discarded());
    var opening = new NoTrumpOpeningPlan(plan.friend(), plan.openingLead(), Optional.empty(),
        true, false, NoTrumpOpeningPlan.Purpose.REQUEST_FRIEND);
    var risk = NoTrumpDistributionEvaluator.sampledLine(kept, plan.discarded(), opening,
        main(stay).suit());
    if (risk.isEmpty()) {
      return best.plan();
    }
    var dist = risk.get();
    // The fast auction policy only chooses a plan. The enclosing round pays its
    // actual chip outcome once, including a backrun if play loses control.
    int entries = stay.recoveryTops() - (plan.openingLead()
        .filter(c -> c.suit() != main(stay).suit()).isPresent() ? 1 : 0);
    if (entries > 0 && dist.fifteenWins() * 2 > dist.samples()) {
      return plan;
    }
    // With no side re-entry, allow for one more two-point trick after a lost lead.
    // Only switch if the sampled line actually breaks and lacks this margin.
    var stats = dist.lineStats();
    if (entries <= 0 && stats.multipleLosses() > 0 && dist.seventeenWins() * 2 < dist.samples()) {
      return suit.plan();
    }
    return best.plan();
  }

  static Comparator<Candidate> preference(DiscardView view) {
    return Comparator
        .comparingInt(Candidate::estimatedLosses)
        .thenComparingInt(c -> c.plan().contract().points())
        .thenComparing(c -> !c.plan().contract().equals(view.contract()))
        .thenComparing(c -> !c.secondCallsJoker())
        .thenComparing(DiscardPlanExplorer::weakMainSideInvitation)
        .thenComparing(Comparator.comparingInt(Candidate::recoveryTops).reversed())
        .thenComparing(Comparator.comparingInt(Candidate::buriedPoints).reversed());
  }

  List<Candidate> candidatesForContract(DiscardView view, Bid awarded, Bid target) {
    return explore(view, awarded, false, target.trump()).stream()
        .filter(c -> c.plan().contract().equals(target)).toList();
  }

  private List<Candidate> explore(DiscardView view, Bid awarded, boolean sampled) {
    return explore(view, awarded, sampled, null);
  }

  List<Candidate> exploreWithBurials(DiscardView view,Bid awarded,List<Candidate> extra) {
    return explore(view,awarded,false,null,extra);
  }

  private List<Candidate> explore(DiscardView view, Bid awarded, boolean sampled, Trump targetTrump) {
    return explore(view,awarded,sampled,targetTrump,null);
  }

  private List<Candidate> explore(DiscardView view, Bid awarded, boolean sampled, Trump targetTrump,
      List<Candidate> extra) {
    var result = new LinkedHashMap<Purpose, Candidate>();
    var sideKeep = new LinkedHashMap<Purpose, Candidate>();
    var drawPlans = new ArrayList<Candidate>();
    var alternatives = new ContestedSideAlternatives(view, sampled || !contestedSideAlternatives);
    if (extra!=null) alternatives.operational=new OperationalBurialAlternatives(preference(view));
    var seen = view.hand().stream().sorted(Comparator.comparing(Card::toCode)).toList();
    for (Trump trump : Trump.values()) {
      if (targetTrump != null && trump != targetTrump) continue;
      var bids = contracts(awarded, view.contract(), trump);
      if (bids.isEmpty()) {
        continue;
      }
      var mighty = Rules.mighty(trump);
      boolean nt = trump == Trump.NO_TRUMP;
      boolean draw = nt && !seen.contains(mighty) && !seen.contains(Joker.INSTANCE);
      if (draw && !seen.contains(Rules.gun(trump)) && (
          seen.stream().filter(c -> c instanceof StandardCard s && s.rank() == Rank.ACE).count() < 2
              || seen.stream().filter(c -> c instanceof StandardCard s && s.suit() == mighty.suit())
              .count() < 2)) {
        continue;
      }
      if (!nt && trump != view.contract().trump()
          &&
          seen.stream().filter(c -> c instanceof StandardCard s && trump.matches(s.suit())).count()
              < 3) {
        continue;
      }
      var original = Arrays.stream(Suit.values())
          .map(s -> DiscardLine.analyze(s, trump, seen, List.of())).toList();
      // A single special-card partnership cannot be spent independently on
      // two broken honor sequences. Check before burial hides either gap.
      if (nt && view.contract().trump() != Trump.NO_TRUMP
          && seen.contains(mighty) != seen.contains(Joker.INSTANCE)
          && splitDevelopment(original)) {
        continue;
      }
      var disposable = seen.stream().filter(c -> !c.equals(mighty) && c != Joker.INSTANCE).toList();
      for (var buried : discards(disposable, original, trump, sampled && !draw,
          !seen.contains(Joker.INSTANCE))) {
        var kept = new ArrayList<>(seen);
        kept.removeAll(buried);
        var lines = Arrays.stream(Suit.values())
            .map(s -> DiscardLine.analyze(s, trump, kept, buried)).toList();
        // 같은 문양의 물패를 남기려고 이미 연결된 탑을 끊지 않는다.
        if (prune && cutsRun(original, lines)) {
          continue;
        }
        if (draw) {
          offerCall(bids, kept, buried, lines, result);
          offerDraw(bids, kept, buried, lines, result);
          if (view.contract().equals(MightyDrawJokerPlan.CONTRACT) && !NoTrumpJokerOpening.requiresWinner(view.contract(), new CardFriend(Joker.INSTANCE))) {
            MightyDrawJokerPlan.opening(kept, buried).ifPresent(first -> {
              var bid = view.contract();
              var friend = new CardFriend(Joker.INSTANCE);
              var plan = new PreparationPlan(bid, buried, friend, Route.MIGHTY_DRAW_JOKER.name(),
                  Optional.of(first));
              var key = new Purpose(bid, Suit.SPADE, Route.MIGHTY_DRAW_JOKER, null, friend, Set.of());
              var spades = lines.get(Suit.SPADE.ordinal());
              int sideTops = lines.stream().filter(l -> l.suit() != Suit.SPADE)
                  .mapToInt(DiscardLine::tops).sum();
              drawPlans.add(new Candidate(key, plan, false, lines, 1,
                  Math.max(1, kept.size() - spades.runAfterSupport() - sideTops),
                  buried.stream().mapToInt(Card::points).sum(), sideTops, spades.outside().size()));
              // Preserve the existing 15NT fallback on the same burial as a comparison,
              // not as a blanket relaxation of the no-control NT gate.
              new Hand(view, List.of(bid), kept, buried, lines,
                  lines.stream().max(Comparator.comparingInt(DiscardLine::size)).orElseThrow(),
                  result, sideKeep, alternatives, sampled).generate();
            });
          }
          continue;
        }
        if (nt && kept.contains(mighty) && kept.contains(Joker.INSTANCE)
            && PersonalStrategyDefaults.enabled(LongMainFullReturn.OPTION)) {
          for (var main : lines) {
            for (var side : lines) {
              if (side == main) continue;
              for (var bid : bids) {
                if (bid.points() != Bid.MAX_POINTS) continue;
                var named = LongMainFullReturn.trial(awarded,view.contract(),bid,buried,lines,main,side);
                var first = LongMainFullReturn.firstTrickTrial(awarded,view.contract(),bid,buried,lines,main,side);
                for (var plan : java.util.stream.Stream.concat(named.stream(),first.stream()).toList()) {
                  var key = new Purpose(bid, main.suit(), Route.LONG_MAIN_FULL_RETURN, side.suit(),
                      plan.friend(), Set.of());
                  var option = new Candidate(key, plan, false, lines, 0, 0,
                      buried.stream().mapToInt(Card::points).sum(), main.tops(), main.outside().size());
                  result.merge(key, option, (old,next) -> preferablePromotion(next,old) ? next : old);
                }
              }
            }
          }
        }
        for (var main : lines) {
          if (main.size() == 0) {
            continue;
          }
          if (nt) {
            if (main.size() < 3 || lines.stream().anyMatch(l -> l.size() > main.size())) {
              continue;
            }
          } else if (!trump.matches(main.suit())
              || prune && trump != view.contract().trump() && main.size() < 3) {
            continue;
          }
          if (prune && (nt || trump != view.contract().trump()) && displaced(original, lines,
              main)) {
            continue;
          }
          new Hand(view, bids, kept, buried, lines, main, result, sideKeep, alternatives, sampled).generate();
        }
      }
    }
    // 여러 목적이 동일한 카드 선택으로 수렴해도 이후 대국은 한 번만 필요하다.
    var distinct = new LinkedHashMap<Actions, Candidate>();
    boolean hasCurrent = result.keySet().stream().anyMatch(k ->
        k.contract().equals(view.contract()) && k.route() != Route.HANDOFF);
    var calls = result.values().stream().filter(Candidate::secondCallsJoker)
        .filter(c -> c.plan().contract().trump() != Trump.NO_TRUMP).toList();
    for (var c : result.values()) {
      if (hasCurrent && c.purpose().route() == Route.HANDOFF) {
        continue;
      }
      if (prune && c.plan().discarded().contains(Rules.gun(c.plan().contract().trump()))
          && calls.stream().anyMatch(call -> preservesCall(call, c))) {
        continue;
      }
      var planned = pressurePlan(c);
      distinct.putIfAbsent(new Actions(planned), planned);
    }
    var logger = java.util.logging.Logger.getLogger("mighty.ai.contract");
    if (!sampled && logger.isLoggable(java.util.logging.Level.FINE)) {
      for (var trump : Trump.values()) {
        for (var bid : contracts(awarded, view.contract(), trump)) {
          var generated = result.values().stream().filter(c -> c.plan().contract().equals(bid)).toList();
          if (generated.isEmpty()) logger.fine("NO_OPERATING_PLAN " + bid);
          for (var candidate : generated) {
            var plan = distinct.get(new Actions(pressurePlan(candidate)));
            String reason = plan == null ? candidate.purpose().route() == Route.HANDOFF
                ? "HANDOFF_REPLACED" : "PRESERVE_CALL"
                : plan.purpose().equals(candidate.purpose()) ? "SHORTLISTED" : "DUPLICATE_ACTION";
            logger.fine(reason + " " + candidate.purpose());
          }
        }
      }
    }
    if (!sampled && result.values().stream().anyMatch(c ->
        NoTrumpRebidRisk.requiresConfirmation(view.contract(), seen, c.plan()))) {
      sideKeep.values().stream()
          .filter(c -> protectedSideRun(c) > protectedSideRun(result.get(c.purpose())))
          .sorted(Comparator.<Candidate>comparingInt(DiscardPlanExplorer::protectedSideRun).reversed()
              .thenComparing(preference(view)))
          .limit(2)
          .map(DiscardPlanExplorer::pressurePlan)
          .forEach(c -> distinct.putIfAbsent(new Actions(c), c));
    }
    drawPlans.stream().sorted(preference(view)
            .thenComparingInt(c -> c.plan().discarded().contains(Rules.gun(Trump.NO_TRUMP)) ? 0 : 1))
        .limit(2).forEach(c -> distinct.putIfAbsent(new Actions(c), c));
    alternatives.appendTo(distinct, preference(view));
    if (extra!=null) {
      var pair = alternatives.operational.pair(result,distinct.values()).stream()
          .filter(c -> !prune || !c.plan().discarded().contains(Rules.gun(c.plan().contract().trump()))
              || calls.stream().noneMatch(call -> preservesCall(call,c)))
          .map(DiscardPlanExplorer::pressurePlan).toList();
      if(pair.size()==2 && !new Actions(pair.get(0)).equals(new Actions(pair.get(1)))) extra.addAll(pair);
    }
    // Recheck after pressure-plan rewrites and additional shortlisting.
    distinct.values().removeIf(c -> !NoTrumpJokerOpening.permits(c.plan(),
        retained(seen, c.plan().discarded())));
    if (extra != null) extra.removeIf(c -> !NoTrumpJokerOpening.permits(c.plan(),
        retained(seen, c.plan().discarded())));
    if (distinct.isEmpty()) return List.of(emergency(view, awarded, seen));
    if (distinct.values().stream().allMatch(c -> c.plan().publicReturn().isPresent())) {
      var fallback = emergency(view, awarded, seen);
      distinct.put(new Actions(fallback), fallback);
    }
    for (var recovery : NoTrumpFriendRecovery.candidates(view, distinct.values()))
      distinct.putIfAbsent(new Actions(recovery), recovery);
    for (var named : NoTrumpNamedAceAlternatives.candidates(view, distinct.values()))
      distinct.putIfAbsent(new Actions(named), named);
    return List.copyOf(distinct.values());
  }

  private static void offerCall(List<Bid> bids, List<Card> kept, List<Card> buried,
      List<DiscardLine> lines, Map<Purpose, Candidate> result) {
    var nt = Trump.NO_TRUMP;
    var opening = mighty.ai.planning.RecoverySequence.mightyFriendOpening(kept, buried);
    if (opening.isEmpty()) return;
    var gun = Rules.gun(nt);
    var after = mighty.ai.planning.RecoverySequence.after(kept, buried, nt, opening.get(), gun);
    var main = lines.stream().max(Comparator.comparingInt(DiscardLine::tops)
        .thenComparingInt(DiscardLine::size)).orElseThrow();
    var friend = new CardFriend(Rules.mighty(nt));
    for (var bid : bids) {
      var key = new Purpose(bid, main.suit(), Route.CALL_JOKER, opening.get().suit(), friend, Set.of());
      var plan = new PreparationPlan(bid, buried, friend, Route.CALL_JOKER.name(),
          opening, Optional.of(gun));
      var candidate = new Candidate(key, plan, true, lines, 1,
          kept.size() - 2 - after.winners(), buried.stream().mapToInt(Card::points).sum(),
          after.entries().size(), main.outside().size());
      result.merge(key, candidate, (old, next) -> prefer(next, old) ? next : old);
    }
  }

  private static void offerDraw(List<Bid> bids, List<Card> kept, List<Card> buried,
      List<DiscardLine> lines, Map<Purpose, Candidate> result) {
    var primary = lines.get(MightyDrawPlan.PRIMARY.ordinal());
    if (primary.tops() < 3) {
      return;
    }
    var draw = MightyDrawPlan.find(kept, buried);
    if (draw.isEmpty()) {
      return;
    }
    var path = draw.get();
    var friend = new CardFriend(Joker.INSTANCE);
    int entries = lines.stream().filter(l -> l != primary).mapToInt(DiscardLine::tops).sum();
    for (var bid : bids) {
      if (!path.allows(bid) || NoTrumpJokerOpening.requiresWinner(bid, friend)
          && !NoTrumpJokerOpening.wins(kept, buried, path.leads().get(0))) {
        continue;
      }
      var key = new Purpose(bid, primary.suit(), Route.DRAW_MIGHTY, null, friend, Set.of());
      var plan = new PreparationPlan(bid, buried, friend, Route.DRAW_MIGHTY.name(),
          Optional.of(path.leads().get(0)));
      var candidate = new Candidate(key, plan, false, lines, 1, 1 + Math.max(0, path.loose() - 1),
          buried.stream().mapToInt(Card::points).sum(), entries, primary.outside().size());
      result.merge(key, candidate, (old, next) -> prefer(next, old) ? next : old);
    }
  }

  private static double drawControl(Candidate candidate) {
    var kept = candidate.lines().stream().flatMap(line -> line.held().stream()).map(Card.class::cast).toList();
    return MightyDrawPlan.find(kept,candidate.plan().discarded()).orElseThrow().controlProbability();
  }

  private static int promotedByAce(DiscardLine line) {
    if (!line.hasWater() || line.outside().isEmpty() || line.outside().get(0).rank() != Rank.ACE)
      return 0;
    // Only count cards that stand after the actual called ace is played.
    return Math.min(line.size() - 1, line.runAfterSupport());
  }

  private static boolean splitDevelopment(List<DiscardLine> lines) {
    if (lines.stream().anyMatch(l -> l.tops() >= 2 || l.size() >= 6)) {
      return false;
    }
    var broken = lines.stream().filter(l -> l.size() >= 4 && l.exposedPoints() >= 2)
        .filter(l -> l.outside().stream().filter(card -> card.points() > 0
            && card.rank().value() > l.held().get(l.tops() + 1).rank().value()).count() >= 2)
        .toList();
    return broken.size() >= 2 && lines.stream().noneMatch(l -> !broken.contains(l) && l.tops() > 0);
  }

  private static int protectedSideRun(Candidate candidate) {
    return candidate.lines().stream()
        .filter(line -> line.suit() != candidate.purpose().primary() && line.blockers() == 1)
        .mapToInt(line -> (int) line.held().stream().limit(line.runAfterSupport())
            .filter(card -> card.points() > 0).count())
        .max().orElse(0);
  }

  private static Candidate pressurePlan(Candidate c) {
    var p = c.plan();
    var trump = p.contract().trump();
    if (c.secondCallsJoker() || !p.friend().equals(new CardFriend(Rules.mighty(trump)))) {
      return c;
    }
    boolean nt = trump == Trump.NO_TRUMP;
    var primary = main(c);
    var line = c.lines().stream().filter(l -> l == primary || nt && l.size() == primary.size())
        .filter(l -> l.size() >= 3 && l.blockers() == 1 && l.runAfterSupport() >= 2
            && l.high().rank() == Rank.KING)
        .max(Comparator.comparingInt(DiscardLine::runAfterSupport)).orElse(null);
    if (line == null) {
      return c;
    }
    var side = c.lines().stream().filter(l -> l != line && l.tops() > 0).toList();
    if (side.isEmpty()) {
      return c;
    }
    // At NT reserve the side entry. In a suit contract lead a short side
    // winner first, since the opening lead cannot normally be trump.
    var first = nt ? line.high() : side.stream().min(Comparator.comparingInt(DiscardLine::size))
        .orElseThrow().high();
    var plan = new PreparationPlan(p.contract(), p.discarded(), p.friend(), p.reason(),
        Optional.of(first), nt ? Optional.empty() : Optional.of(line.high()));
    return new Candidate(c.purpose(), plan, false, c.lines(), c.support(), c.estimatedLosses(),
        c.buriedPoints(), c.recoveryTops(), c.outsidePrimary(), c.requiresPairedRecovery());
  }

  // 기루와 초구를 유지할 때, 외부 조커에 한 구를 내주는 시점을 선택할 수 있도록 한다.
  private static boolean preservesCall(Candidate call, Candidate other) {
    if (!call.plan().contract().equals(other.plan().contract())
        || !call.plan().friend().equals(other.plan().friend())
        || !main(call).held().containsAll(main(other).held())) {
      return false;
    }
    if (!call.plan().openingLead().equals(other.plan().openingLead())
        && (other.purpose().route() != Route.VOID && other.purpose().route() != Route.RECOVER
        || call.recoveryTops() < other.recoveryTops())) {
      return false;
    }
    var gun = Rules.gun(call.plan().contract().trump());
    int callTrick = call.lines().get(gun.suit().ordinal()).size() == 1 ? 1 : 0;
    if (call.estimatedLosses() > other.estimatedLosses() + callTrick) {
      return false;
    }
    var opener = call.plan().openingLead().orElseThrow();
    return call.lines().get(opener.suit().ordinal()).tops() >= 1
        && call.buriedPoints() >= other.buriedPoints();
  }

  private static Collection<List<Card>> discards(List<Card> cards, List<DiscardLine> original,
      Trump trump, boolean sampled, boolean externalJoker) {
    if (!sampled) {
      var all = new ArrayList<List<Card>>();
      for (int i = 0; i < cards.size() - 2; i++) {
        for (int j = i + 1; j < cards.size() - 1; j++) {
          for (int k = j + 1; k < cards.size(); k++) {
            all.add(List.of(cards.get(i), cards.get(j), cards.get(k)));
          }
        }
      }
      return all;
    }
    // 가상 입찰에서는 주력 보존, 부기루별 정리, 콜 카드 보존만 한 번씩 만든다.
    var main = original.stream().filter(l -> trump == Trump.NO_TRUMP || trump.matches(l.suit()))
        .max(Comparator.comparingInt(DiscardLine::size).thenComparingInt(DiscardLine::tops))
        .orElseThrow();
    var tops = new HashSet<Card>();
    for (var line : original) {
      tops.addAll(line.held().subList(0, line.tops()));
    }
    var result = new LinkedHashSet<List<Card>>();
    for (var line : original) {
      if (line.size() == 0 && line != main) {
        continue;
      }
      var order = Comparator.comparing((StandardCard c) -> tops.contains(c))
          .thenComparing(c -> c.suit() == main.suit())
          .thenComparing(c -> line == main ? externalJoker && c.equals(Rules.gun(trump))
              : c.suit() != line.suit())
          .thenComparing(Comparator.comparingInt(StandardCard::points).reversed())
          .thenComparingInt(c -> c.rank().value());
      result.add(cards.stream().map(StandardCard.class::cast).sorted(order).limit(3)
          .map(Card.class::cast).sorted(Comparator.comparing(Card::toCode)).toList());
    }
    if (trump == Trump.NO_TRUMP && !externalJoker) {
      for (var side : original) {
        if (side == main || !side.hasWater() || promotedByAce(side) < 2) continue;
        // Keep the low call and the consecutive ranks it actually promotes.
        var protect = new HashSet<Card>(side.held().subList(0, promotedByAce(side)));
        protect.add(side.low());
        for (boolean reservePromotedMain : new boolean[] {true, false}) {
          var mainRun = reservePromotedMain ? main.held().subList(0, main.runAfterSupport()) : List.of();
          var buried = cards.stream().map(StandardCard.class::cast)
              .filter(card -> !tops.contains(card) && !protect.contains(card) && !mainRun.contains(card))
              .sorted(Comparator.comparing((StandardCard card) -> card.suit() == main.suit())
                  .thenComparing(Comparator.comparingInt(StandardCard::points).reversed())
                  .thenComparingInt(card -> card.rank().value()).thenComparing(Card::toCode))
              .limit(3).map(Card.class::cast).sorted(Comparator.comparing(Card::toCode)).toList();
          if (buried.size() == 3) result.add(buried);
        }
      }
    }
    // A side pair may become winners after one outside honor falls. Try it
    // only if the three discards clear every other unprotected side card.
    for (var side : original) {
      if (side == main || side.size() < 2 || side.tops() >= 2 || side.runAfterSupport() < 2)
        continue;
      var pair = side.held().subList(0, 2);
      var buried = cards.stream().filter(card -> !tops.contains(card) && !pair.contains(card)
          && ((StandardCard) card).suit() != main.suit()).toList();
      if (buried.size() == 3 && result.add(buried)) break;
    }
    return result;
  }

  // 수행 상한을 넘긴 강제 공약에서도 특수 카드를 보존하고 합법적인 준비를 끝낸다.
  private static List<Card> retained(List<Card> seen, List<Card> buried) {
    var kept = new ArrayList<>(seen);
    kept.removeAll(buried);
    return kept;
  }

  static PreparationPlan emergencyKeeping(DiscardView view) {
    return emergency(view, view.contract(), view.hand(), true).plan();
  }

  private static Candidate emergency(DiscardView view, Bid awarded, List<Card> seen) {
    return emergency(view, awarded, seen, false);
  }

  private static Candidate emergency(DiscardView view, Bid awarded, List<Card> seen,
      boolean keepContract) {
    Bid bid = view.contract();
    if (!keepContract && bid.trump() == Trump.NO_TRUMP && !seen.contains(Joker.INSTANCE)
        && !seen.contains(Rules.mighty(bid.trump()))) {
      bid = Arrays.stream(Trump.values()).filter(t -> t != Trump.NO_TRUMP)
          .flatMap(t -> contracts(awarded, view.contract(), t).stream().limit(1))
          .max(Comparator.comparingLong(b -> seen.stream().filter(c ->
              c instanceof StandardCard s && b.trump().matches(s.suit())).count()))
          .orElse(bid);
    }
    var trump = bid.trump();
    var mighty = Rules.mighty(trump);
    var buried = seen.stream().filter(c -> c instanceof StandardCard && !c.equals(mighty))
        .map(StandardCard.class::cast)
        .sorted(Comparator.comparing((StandardCard c) -> trump.matches(c.suit()))
            .thenComparing(c -> c.rank() == Rank.ACE)
            .thenComparing(Comparator.comparingInt(StandardCard::points).reversed())
            .thenComparingInt(c -> c.rank().value()))
        .limit(3).map(Card.class::cast).toList();
    var kept = new ArrayList<>(seen);
    kept.removeAll(buried);
    var lines = Arrays.stream(Suit.values()).map(s -> DiscardLine.analyze(s, trump, kept, buried))
        .toList();
    var main = lines.stream().filter(l -> trump == Trump.NO_TRUMP || trump.matches(l.suit()))
        .max(Comparator.comparingInt(DiscardLine::size)).orElseThrow();
    FriendSelection friend = !kept.contains(mighty) ? new CardFriend(mighty)
        : !kept.contains(Joker.INSTANCE) ? new CardFriend(Joker.INSTANCE)
            : SpecialFriend.FIRST_TRICK;
    var first = LegalActions.legalActions(
            new LegalActionContext(kept, trump, new TrickNumber(1), List.of()))
        .stream().filter(StandardPlay.class::isInstance).map(StandardPlay.class::cast)
        .map(StandardPlay::card).min(Comparator.comparing((StandardCard c) -> c.equals(mighty))
            .thenComparingInt(Card::points).thenComparingInt(c -> c.rank().value()));
    var plan = NoTrumpJokerOpening.finish(new PreparationPlan(bid, buried, friend, "HANDOFF", first),
        kept);
    return new Candidate(new Purpose(bid, main.suit(), Route.HANDOFF, null, plan.friend(), Set.of()), plan,
        false, lines, 1, main.loose(), buried.stream().mapToInt(Card::points).sum(),
        lines.stream().filter(l -> l != main).mapToInt(DiscardLine::tops).sum(),
        main.outside().size());
  }

  private static boolean cutsRun(List<DiscardLine> original, List<DiscardLine> lines) {
    for (int i = 0; i < lines.size(); i++) {
      var line = lines.get(i);
      if (line.loose() > 0 && line.tops() < original.get(i).tops()) {
        return true;
      }
    }
    return false;
  }

  // 버리기 전부터 더 길고 탑도 많은 문양을 줄여서 주력을 바꾸는 경우.
  private static boolean displaced(List<DiscardLine> original, List<DiscardLine> lines,
      DiscardLine main) {
    var before = original.get(main.suit().ordinal());
    for (var other : original) {
      if (other.size() > before.size() && other.tops() > before.tops()
          && lines.get(other.suit().ordinal()).size() < other.size()) {
        return true;
      }
    }
    return false;
  }

  private record Actions(Bid contract, List<Card> buried, FriendSelection friend,
      Optional<StandardCard> first, Optional<StandardCard> second, boolean call, Optional<Suit> returnSuit) {
    Actions(Candidate c) {
      this(c.plan().contract(), c.plan().discarded(), c.plan().friend(),
          c.plan().openingLead(), c.plan().secondLead(), c.secondCallsJoker(), c.plan().publicReturn());
    }
  }

  static List<Bid> contracts(Bid awarded, Bid current, Trump trump) {
    var result = new ArrayList<Bid>();
    for (int n = current.points(); n <= Bid.MAX_POINTS; n++) {
      var bid = new Bid(n, trump);
      if (ContractChangeRules.canChange(awarded, current, bid, GamePhase.DISCARD)) {
        result.add(bid);
      }
    }
    return result;
  }

  /**
   * Retain a bounded alternative for settlement after ordinary route deduplication.
   * A public bid is a reason to compare burials, not to assign the bidder a card
   * or force a discard. Ignore the fast structural picker and full contracts.
   */
  private static final class ContestedSideAlternatives {
    private OperationalBurialAlternatives operational;
    private final Bid current;
    private final Suit contested;
    private final Set<StandardCard> ordinaryWinners;
    private final Map<Integer, Map<Actions, Candidate>> shortlist = new LinkedHashMap<>();

    ContestedSideAlternatives(DiscardView view, boolean sampled) {
      current = view.contract();
      contested = sampled || current.trump() != Trump.NO_TRUMP
              || current.points() == Bid.MAX_POINTS ? null
          : view.auction().stream()
              .filter(p -> !p.seat().equals(view.self()))
              .filter(p -> p.action() instanceof BidOffer offer
                  && offer.bid().points() >= 16 && offer.bid().trump() != Trump.NO_TRUMP)
              .map(p -> ((BidOffer) p.action()).bid())
              .reduce((a, b) -> a.points() > b.points() ? a : b)
              .flatMap(bid -> PublicContractHistory.suitOf(bid.trump())).orElse(null);
      ordinaryWinners = contested == null ? Set.of() : Arrays.stream(Suit.values())
          .map(s -> DiscardLine.analyze(s, current.trump(), view.hand(), List.of()))
          .flatMap(line -> line.held().stream().limit(line.tops()))
          .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    void consider(Candidate candidate) {
      var plan = candidate.plan();
      if (operational!=null && plan.contract().equals(current)) operational.consider(candidate);
      if (contested == null || !plan.contract().equals(current)
          || candidate.purpose().primary() == contested || candidate.purpose().side() == contested
          || !(plan.friend() instanceof CardFriend)
          || plan.openingLead().filter(card -> card.suit() == contested).isPresent()
          || plan.secondLead().filter(card -> card.suit() == contested).isPresent()) return;
      var side = candidate.lines().get(contested.ordinal());
      var primary = main(candidate);
      // These are two different exposures. A low single can be stripped or
      // shed; a void need not follow. A contested top is not a loss card.
      if (side.size() > 1 || side.size() == 1 && !side.hasWater()
          || plan.discarded().stream().noneMatch(c -> c instanceof StandardCard card
              && card.suit() == contested)
          || plan.discarded().stream().anyMatch(ordinaryWinners::contains)
          || candidate.recoveryTops() == 0 || primary.tops() == 0) return;
      var candidates = shortlist.computeIfAbsent(side.size(), unused -> new LinkedHashMap<>());
      var actions = new Actions(candidate);
      if (candidates.containsKey(actions)) return;
      candidates.put(actions, candidate);
      // Retain a spare for the common case in which the best burial already
      // survives ordinary route deduplication.
      if (candidates.size() > 2) {
        var worst = candidates.entrySet().stream()
            .max(Map.Entry.comparingByValue(ORDER)).orElseThrow().getKey();
        candidates.remove(worst);
      }
    }

    private static final Comparator<Candidate> ORDER =
        Comparator.comparingInt(Candidate::estimatedLosses)
            .thenComparing(Comparator.comparingInt(Candidate::recoveryTops).reversed())
            .thenComparing(Comparator.comparingInt(Candidate::buriedPoints).reversed());

    void appendTo(Map<Actions, Candidate> distinct, Comparator<Candidate> preference) {
      if (shortlist.isEmpty()) return;
      var baseline = distinct.values().stream()
          .filter(c -> c.plan().contract().equals(current) && c.plan().publicReturn().isEmpty())
          .min(preference);
      if (baseline.isEmpty()) return;
      for (var candidates : shortlist.values()) {
        candidates.values().stream().map(DiscardPlanExplorer::pressurePlan)
            .filter(c -> !distinct.containsKey(new Actions(c)))
            // No complete paired sample means the ordinary fallback stays in charge.
            .filter(c -> preference.compare(c, baseline.orElseThrow()) >= 0)
            .min(ORDER).ifPresent(c -> distinct.put(new Actions(c), c));
      }
    }
  }

  private final class Hand {

    final DiscardView view;
    final List<Bid> bids;
    final List<Card> kept, buried;
    final List<DiscardLine> lines, sides;
    final DiscardLine main;
    final Map<Purpose, Candidate> result;
    final Map<Purpose, Candidate> sideKeep;
    final ContestedSideAlternatives alternatives;
    final boolean sampled;
    final boolean riskyNoTrump;
    final Trump trump;
    final boolean mighty, joker, nt;
    final StandardCard gun, sideTop;
    final int loose, tops;
    final Set<Card> openings = new HashSet<>();

    Hand(DiscardView view, List<Bid> bids, List<Card> kept, List<Card> buried,
        List<DiscardLine> lines, DiscardLine main, Map<Purpose, Candidate> result,
        Map<Purpose, Candidate> sideKeep, ContestedSideAlternatives alternatives, boolean sampled) {
      this.view = view;
      this.bids = bids;
      this.kept = kept;
      this.buried = buried;
      this.lines = lines;
      this.main = main;
      this.result = result;
      this.sideKeep = sideKeep;
      this.alternatives = alternatives;
      this.sampled = sampled;
      trump = bids.get(0).trump();
      nt = trump == Trump.NO_TRUMP;
      riskyNoTrump = nt && NoTrumpRebidRisk.requiresConfirmation(view.contract(), view.hand(),
          new PreparationPlan(bids.get(0), buried, SpecialFriend.NONE, ""));
      mighty = kept.contains(Rules.mighty(trump));
      joker = kept.contains(Joker.INSTANCE);
      gun = Rules.gun(trump);
      sides = lines.stream().filter(l -> l != main && l.size() > 0).toList();
      loose = sides.stream().mapToInt(DiscardLine::loose).sum();
      tops = sides.stream().mapToInt(DiscardLine::tops).sum();
      sideTop = sides.stream().filter(l -> l.tops() > 0)
          .max(Comparator.comparingInt(DiscardLine::tops)).map(DiscardLine::high).orElse(null);
      for (var action : LegalActions.legalActions(
          new LegalActionContext(kept, trump, new TrickNumber(1), List.of()))) {
        if (action instanceof StandardPlay play) {
          openings.add(play.card());
        }
      }
    }

    private void offerCurrentSuitHandoff() {
      // 현재 기루 공약은 뚜렷한 승격 문양이 없어도 합법적인 지원 요청을 남긴다.
      if (!nt && view.contract().trump() == trump) {
        FriendSelection helper = !mighty ? new CardFriend(Rules.mighty(trump))
            : !joker ? new CardFriend(Joker.INSTANCE) : SpecialFriend.FIRST_TRICK;
        var opening = openings.stream().map(StandardCard.class::cast)
            .min(Comparator.comparingInt((StandardCard c) -> c.equals(Rules.mighty(trump)) ? 1 : 0)
                .thenComparingInt(Card::points).thenComparingInt(c -> c.rank().value())
                .thenComparing(Card::toCode));
        if (!mighty && sides.size() == 1 && main.size() > kept.size() / 2) {
          var side = sides.get(0);
          if (side.hasWater() && side.developable() && side.high().points() > 0) {
            offer(Route.TWO_SUITS, side.suit(), helper, side.low(), null, false);
          }
        }
        opening.ifPresent(c -> offer(Route.HANDOFF, null, helper, c, null, false));
      }
    }

    // 기존 목적별 최적 버림과 별도로, 같은 열 장으로 진입과 회수를 연결하는 경로를 보존한다.
    // 입찰 모의배패의 빠른 선택에는 추가하지 않는다.
    private void connectedEntries() {
      if (sampled || !mighty || main.size() < 4) return;
      if (!nt) {
        if (!joker && view.contract().trump() == Trump.NO_TRUMP && main.size() >= kept.size() / 2
            && sideTop == null && main.hasWater() && bids.get(0).points() < Bid.MAX_POINTS) {
          var first = Rules.mighty(trump);
          if (openings.contains(first)) {
            var bid = bids.get(0);
            var friend = new CardFriend(Joker.INSTANCE);
            var key = new Purpose(bid, main.suit(), Route.SPECIAL, null, friend, Set.of());
            var plan = new PreparationPlan(bid, buried, friend, Route.SPECIAL.name(), Optional.of(first));
            var recovery = new Candidate(key, plan, false, lines, 1, loose,
                buried.stream().mapToInt(Card::points).sum(), tops, main.outside().size());
            result.merge(key, recovery, (old, next) -> prefer(next, old) ? next : old);
          }
        }
        if (joker && main.tops() == 0 && main.size() >= 5 && loose == 0 && tops >= 3
            && !buried.stream().anyMatch(c -> c instanceof StandardCard s && trump.matches(s.suit()))) {
          for (var side : sides) {
            if (side.size() == 2 && side.tops() == 2 && side.low().points() > 0) {
              bids.stream().filter(b -> b.points() > view.contract().points() && b.points() < Bid.MAX_POINTS)
                  .findFirst().ifPresent(b -> compareEntry(b, side, side.low(), main.outside().get(0), 1));
            }
          }
        }
        return;
      }
      if (!joker || main.outside().isEmpty()) return;
      var floor = bids.get(0);
      if (floor.points() >= Bid.MAX_POINTS) return;
      if (sides.size() == 1 && main.hasWater() && main.tops() == 0
          && main.suit() == Rules.mighty(trump).suit() && tops > 0 && main.high().points() > 0
          && main.outside().get(0).rank() == Rank.KING) {
        compareEntry(floor, main, main.low(), main.outside().get(0), 1);
      }
      if (main.tops() >= 3 && main.hasWater()) {
        for (var side : sides) {
          if (!side.hasWater() || side.outside().isEmpty()) continue;
          var named = side.outside().get(0);
          if (side.tops() > 0 && side.size() >= 3 && named.points() > 0
              && sides.stream().filter(l -> l != side).allMatch(l -> l.size() == 1 && l.hasWater())) {
            compareEntry(floor, side, side.low(), named, 1);
            if (sides.size() == 1 && main.size() >= 4 && side.size() >= 3) {
              bids.stream().filter(b -> b.points() == Bid.MAX_POINTS)
                  .forEach(b -> compareEntry(b, side, side.low(), named, 1));
            }
          }
          if (side.size() == 1 && named.rank() == Rank.ACE && sides.stream()
              .anyMatch(l -> l.tops() > 0 && l.size() >= 3)) {
            compareEntry(floor, side, side.low(), named, 1);
          }
        }
      }
      if (floor.points() == 15 && main.high().rank() == Rank.KING
          && main.runAfterSupport() >= 2 && main.hasWater() && sides.size() == 2 && tops > 0) {
        for (var side : sides) {
          if (side.high().rank() == Rank.KING && side.hasWater() && side.low().points() == 0
              && !side.low().equals(gun) && !side.outside().isEmpty()
              && side.outside().get(0).rank() == Rank.ACE) {
            compareEntry(floor, side, side.low(), main.outside().get(0), 2);
          }
        }
      }
    }

    private void compareEntry(Bid bid, DiscardLine side, StandardCard first,
        StandardCard target, int risk) {
      if (!openings.contains(first) || !target.suit().equals(side.suit()) && nt
          && target.rank() != Rank.ACE) return;
      var friend = new CardFriend(target);
      var key = new Purpose(bid, main.suit(), Route.CONNECTED_ENTRY, side.suit(), friend, Set.of());
      var plan = new PreparationPlan(bid, buried, friend, Route.CONNECTED_ENTRY.name(), Optional.of(first));
      var candidate = new Candidate(key, plan, false, lines, 1, risk,
          buried.stream().mapToInt(Card::points).sum(), tops, main.outside().size());
      result.merge(key, candidate, (old, next) -> prefer(next, old) ? next : old);
    }

    void generate() {
      connectedEntries();
      if (nt && mighty && joker && main.tops() > 0 && main.loose() > 0) {
        for (var bid : bids) {
          if (bid.points() != Bid.MAX_POINTS) continue;
          for (var line : sides) {
            int promoted = promotedByAce(line);
            if (promoted < 2 || !openings.contains(line.low())
                || lines.stream().anyMatch(other -> other != main && other != line && other.loose() != 0)
                || line.loose() - promoted - 1 != 0) continue;
            var friend = new CardFriend(line.outside().get(0));
            var key = new Purpose(bid, main.suit(), Route.NAMED_ACE_PROMOTION, line.suit(), friend, Set.of());
            // Two controls are reserved for the handoff and main. The return
            // and its ranks still have to work in the paired rollout.
            var plan = new PreparationPlan(bid, buried, friend, Route.NAMED_ACE_PROMOTION.name(),
                Optional.of(line.low()), Optional.empty(), Optional.of(main.suit()));
            var option = new Candidate(key, plan, false, lines, 0, 0,
                buried.stream().mapToInt(Card::points).sum(), tops + promoted, main.outside().size());
            result.merge(key, option, (old, next) -> preferablePromotion(next, old) ? next : old);
          }
        }
      }
      // Compare the one-extra-trick line only when the main already stands.
      // The low entry empties its suit; the partner's secured top is not assumed.
      if (nt && mighty && !joker && main.size() >= 4
          && main.tops() >= 3 && main.loose() <= 1 && loose >= 2 && loose <= 3) {
        var mightyCard = Rules.mighty(trump);
        for (var side : sides) {
          if (side.size() == 1 && side.hasWater() && side.suit() != mightyCard.suit()
              && !side.low().equals(gun)) {
            offer(Route.ONE_TRICK_SHEDDING, side.suit(), new CardFriend(Joker.INSTANCE),
                mightyCard, side.low(), false);
          }
        }
      }
      // A toss is not another entry: own main must already be a run and
      // there must be no independent side top to receive a return.
      if (nt && mighty && joker && main.size() >= 4 && main.tops() == main.size()
          && sides.size() >= 2 && tops == 0) {
        for (var side : sides) {
          var ace = new StandardCard(side.suit(), Rank.ACE);
          if (ace.equals(Rules.mighty(trump)) || !side.outside().contains(ace)
              || !side.hasWater() || side.low().equals(gun)
              || !view.auction().stream().anyMatch(p -> !p.seat().equals(view.self())
                  && p.action() instanceof BidOffer bid && bid.bid().points() >= 15
                  && bid.bid().trump().matches(side.suit()))) continue;
          offer(Route.NO_TRUMP_TOSS, side.suit(), new CardFriend(ace),
              main.high(), null, false);
        }
      }
      // A low side card is an entry, not a conceded trick, when we keep
      // its ace and can explicitly call the external king to take over.
      var namedShape = nt ? main.size() >= 5 && main.tops() > 0 : main.size() >= 4;
      if (namedShape && view.contract().points() >= (nt ? 16 : 15))
        NamedKingEntryPlan.candidates(kept, buried, trump, main.suit()).forEach(entry ->
            offer(Route.NAMED_KING_ENTRY, entry.opening().suit(), new CardFriend(entry.friend()),
                entry.opening(), null, false));
      offerCurrentSuitHandoff();
      if (nt && !joker && mighty && !kept.contains(gun)
          && lines.stream().allMatch(line -> line.loose() == 0)) {
        // 조커 한 구를 허용하고 마이티로 회수한다. 조커프 무실점 경로도 남긴다.
        var opening = lines.stream().filter(line -> line.size() > 0)
            .min(Comparator.comparingInt(DiscardLine::size)).orElseThrow();
        offer(Route.JOKER_LOSS, null, SpecialFriend.NONE, opening.high(), null, false);
        offer(Route.RUN, null, new CardFriend(Joker.INSTANCE), opening.high(), null, false);
      }
      if (nt && !joker && mighty && !kept.contains(gun)) {
        request(new CardFriend(Joker.INSTANCE));
        return;
      }
      if (!mighty) {
        request(new CardFriend(Rules.mighty(trump)));
        return;
      }
      if (!joker) {
        request(new CardFriend(Joker.INSTANCE));
        if (nt && (sideTop == null || !kept.contains(gun))) {
          return;
        }
      }
      if (!nt && mighty && joker && loose == 0 && main.tops() == 0 && main.hasWater()) {
        requestTrumpReturn();
      }
      if (mighty && joker && main.tops() > 0) {
        if (loose == 0) {
          offer(Route.RUN, null, SpecialFriend.NONE, main.high(), null, false);
        }
        for (var side : sides) {
          // One deliberate concession needs a source of later winners. A thin
          // main plus water in multiple side suits is not a one-loss solo line.
          if (side.hasWater() && loose > 0
              && (main.tops() >= 3 || sides.stream().filter(l -> l.loose() > 0).count() <= 1)) {
            offer(Route.CONCEDE, null, SpecialFriend.NONE, side.low(), null, false);
          }
        }
      }
      if (nt && !joker) {
        // 총에 조커가 빠져도 다른 문양의 미승격 카드를 동시에 정리할 수는 없다.
        // 마이티 한 번으로 남은 위험을 덮을 수 있는 경우에만 솔을 비교한다.
        var call = lines.get(gun.suit().ordinal());
        int exposed = lines.stream().mapToInt(DiscardLine::loose).sum()
            - (call.held().stream().skip(call.tops()).anyMatch(gun::equals) ? 1 : 0);
        if (sampled || exposed <= 1)
          offer(Route.CALL_JOKER, null, SpecialFriend.NONE, sideTop, gun, true);
        // 주력의 A를 먼저 쓰고 조커를 제거한 뒤 외부 상위 한 장을 프렌드로 연결한다.
        if (main.tops() > 0 && main.high().rank() == Rank.ACE
            && main.suit() != gun.suit() && main.runAfterSupport() > main.tops()
            && main.hasWater() && !main.outside().isEmpty()) {
          offer(Route.CALL_JOKER, main.suit(), new CardFriend(main.outside().get(0)),
              main.high(), gun, true);
        }
        return;
      }
      for (var line : lines) {
        if (!line.hasWater() || line.low().equals(gun) && !joker) {
          continue;
        }
        // 세 회전 안에 이미 연결된 탑만으로 밀 수 있으면 초구 지원을 요청하지 않는다.
        if (line.developable() && (!prune || line.loose() > 1 && line.tops() < 3)
            || line == main && line.blockers() > 0 && line.blockers() <= 3) {
          var side = line == main ? null : line.suit();
          if (Boolean.getBoolean("mighty.experimental.noTrumpNamedAcePromotion")
              && nt && view.contract().points() >= 16 && view.contract().points() < Bid.MAX_POINTS
              && mighty && joker && line == main && main.size() >= 5 && main.blockers() == 2
              && main.outside().get(0).rank() == Rank.ACE
              && main.outside().get(1).rank() == Rank.KING
              && main.high().rank() == Rank.QUEEN && main.low().points() == 0
              && !main.low().equals(gun)) {
            var aceFriend = new CardFriend(main.outside().get(0));
            for (var entry : sides) {
              if (entry.tops() >= 1 && entry.high().rank() == Rank.ACE
                  && !entry.high().equals(Rules.mighty(trump))) {
                offer(Route.SIDE_ENTRY, entry.suit(), aceFriend, entry.high(), main.low(), false);
              }
            }
          }
          if (line.blockers() == 1) {
            var blocker = line.outside().get(0);
            var helper = new CardFriend(blocker);
            offer(Route.CALL_TOP, side, helper, line.low(), null, false);
            // 주력 A를 요청하기 전, 사이드 A를 먼저 써서 프렌드의 K도 승구로 만든다.
            if (nt && line == main && main.size() >= 4 && blocker.rank() == Rank.ACE
                && main.high().rank() == Rank.KING && view.contract().points() < Bid.MAX_POINTS) {
              for (var entry : sides) {
                if (entry.tops() == 1 && entry.high().rank() == Rank.ACE
                    && !view.hand().contains(new StandardCard(entry.suit(), Rank.KING))) {
                  offer(Route.SIDE_ENTRY, entry.suit(), helper, entry.high(), line.low(), false);
                }
              }
            }
          }
          offer(Route.FIRST_TRICK, side, SpecialFriend.FIRST_TRICK, line.low(), null, false);
        }
      }
    }

    void request(CardFriend friend) {
      if (nt && main.tops() == 0 && !main.developable()) {
        offerMainMightyInvitation(friend);
        return;
      }
      var singletonCash = SideSupport.mightySingletonCash(kept, buried, trump, friend)
          .filter(openings::contains);
      singletonCash.ifPresent(card -> SideSupport.lowTrumpDraw(kept, trump).ifPresent(draw -> {
        offer(Route.SPECIAL, null, friend, card, draw, false);
        // Compare the other independent side master without cashing our void card.
        // Preserve each distinct reserve suit; the same-burial routes are not interchangeable.
        for (var reserve : sides) {
          if (reserve.suit() != card.suit() && reserve.high().rank() == Rank.ACE)
            offer(Route.SIDE_ENTRY, reserve.suit(), friend, reserve.high(), draw, false);
        }
      }));
      // A poor side card can be resolved by the allied Mighty even if there
      // is no promotion or public bid in that side. Price the independent
      // main with Joker reserved for recovery; normal main-call routes stay.
      if (nt) for (var entry : MightySideResolution.openings(kept,buried,main.suit(),friend)) {
        offer(Route.MIGHTY_SIDE_RESOLUTION,entry.suit(),friend,entry,null,false);
      }
      var support = SideSupport.opening(kept, buried, trump, friend).filter(openings::contains);
      support.filter(card -> singletonCash.isEmpty() || card.points() > 0
              || hasIndependentSideDevelopment(card.suit(), friend))
          .ifPresent(card -> offer(Route.DEVELOP, card.suit(), friend, card, null, false));
      if (!joker && friend.card().equals(Rules.mighty(trump)) && kept.contains(gun)
          && sideTop != null) {
        offer(Route.CALL_JOKER, null, friend, sideTop, gun, true);
      }
      if (main.hasWater() && sideTop != null) {
        var lead = nt && friend.card() == Joker.INSTANCE
            ? NoTrumpOpeningPlanner.sideKingForJoker(kept, main.suit()).orElse(sideTop)
            : sideTop;
        offer(Route.SPECIAL, null, friend, lead, main.low(), false);
        if (!lead.equals(sideTop)) {
          offer(Route.SIDE_ENTRY, null, friend, sideTop, main.low(), false);
        }
        // 사이드 A 아래 물패를 모아 다른 문양을 비운 안도 같은 초구로 비교한다.
        if (nt && sides.size() < Suit.values().length - 1 && sides.stream().anyMatch(
            l -> l.suit() == sideTop.suit() && l.loose() > 1)) {
          offer(Route.SIDE_ENTRY, null, friend, sideTop, main.low(), false);
        }
      }
      if (!nt && sideTop != null && main.blockers() == 1) {
        offer(Route.SPECIAL, main.suit(), friend, sideTop, main.high(), false);
      }
      for (var line : sides) {
        // 부기루 연속 상위로 외부 탑을 유도하거나 마이티 아래의 탑으로 선을 지킨다.
        if (!nt && line.size() >= 2 && line.blockers() <= 1 && line.runAfterSupport() >= 2
            && line.high().points() > 0 && line.held().get(1).points() > 0) {
          offer(Route.LEAD_RUN, line.suit(), friend, line.high(), null, false);
        }
        if (support.isPresent() && support.get().suit() == line.suit()) {
          continue;
        }
        if (!line.hasWater() || line.low().equals(gun) && !joker) {
          continue;
        }
        // Keep a real side run or public support evidence, but do not value a speculative
        // low invitation under our only re-entry as if it were an independent opening win.
        boolean sideInvitation = singletonCash.isEmpty() || line.tops() == 0
            || hasIndependentSideDevelopment(line.suit(), friend);
        if (sideInvitation && (line.developable() || supported(line.suit(), friend))) {
          offer(Route.DEVELOP, line.suit(), friend, line.low(), null, false);
        }
        if (line.tops() > 0 && sideInvitation) {
          offer(Route.RECOVER, line.suit(), friend, line.low(), null, false);
        }
        if (!nt && line.size() == 1) {
          offer(Route.VOID, line.suit(), friend, line.low(), null, false);
        }
      }
      if (sideTop == null && main.hasWater()) {
        offer(Route.SPECIAL, null, friend, main.low(), null, false);
      }
      // Keep the existing top-first alternative ahead on an untested tie.
      offerMainMightyInvitation(friend);
    }

    private void offerMainMightyInvitation(CardFriend friend) {
      if (!needsMightyInMain(friend)) return;
      var invitation = NoTrumpOpeningPlanner.plan(BiddingHand.from(kept), buried, friend,
          view.contract().points(), List.of(view.contract()));
      if (invitation.purpose() == NoTrumpOpeningPlan.Purpose.REQUEST_FRIEND)
        invitation.opening().filter(card -> card.suit() == main.suit() && card.points() == 0)
            .ifPresent(card -> offer(Route.MAIN_MIGHTY_INVITATION, null, friend, card, null, false));
    }

    private boolean hasIndependentSideDevelopment(Suit suit, FriendSelection friend) {
      var line = lines.get(suit.ordinal());
      return line.promoted() >= 2 || supported(suit, friend);
    }

    private boolean needsMightyInMain(FriendSelection friend) {
      return nt && view.contract().trump() == Trump.NO_TRUMP
          && view.contract().points() >= 16 && view.contract().points() < Bid.MAX_POINTS
          && joker && !mighty && friend.equals(new CardFriend(Rules.mighty(trump)))
          && main.size() > kept.size() / 2 && main.tops() == 0 && main.blockers() >= 2
          && sideTop != null && sides.stream().noneMatch(line -> line.tops() >= 3);
    }

    boolean supported(Suit suit, FriendSelection friend) {
      if (!(friend instanceof CardFriend f)) {
        return false;
      }
      return view.auction().stream().anyMatch(entry -> !entry.seat().equals(view.self())
          && entry.action() instanceof BidOffer offer && offer.bid().trump().matches(suit)
          && (f.card() instanceof StandardCard c && c.suit() == suit
          || offer.bid().points() >= 16 && !main.outside().isEmpty()
          && (f.card() == Joker.INSTANCE || f.card().equals(Rules.mighty(trump)))));
    }

    // 외부 상위 여러 장이 한 구에 빠질 수 있다. 반환과 승격은 대국에서 검증한다.
    private void requestTrumpReturn() {
      var target = SuitFriendPlan.choose(BiddingHand.from(kept), buried, trump);
      if (target.isEmpty() || target.get().openingSuit() != main.suit()) {
        return;
      }
      var opening = sides.stream()
          .filter(line -> line.tops() > 0 && openings.contains(line.high()))
          .min(Comparator.comparingLong(line -> view.hand().stream()
              .filter(c -> c instanceof StandardCard card && card.suit() == line.suit())
              .count()));
      opening.ifPresent(line -> offer(Route.TRUMP_RETURN, line.suit(), target.get().selection(),
          line.high(), main.low(), false));
    }

    void offer(Route route, Suit side, FriendSelection friend, StandardCard first,
        StandardCard second, boolean call) {
      if (first == null || first.equals(second) || !openings.contains(first)
          || needsMightyInMain(friend) && spendsMightyOnSide(nt, main.suit(), route, friend, first, second)
          || NoTrumpJokerOpening.requiresWinner(bids.get(0), friend)
              && !NoTrumpJokerOpening.wins(kept, buried, first)) {
        return;
      }
      boolean solo = friend == SpecialFriend.NONE;
      int help = solo ? 0 : route == Route.MIGHTY_SIDE_RESOLUTION ? 1 : supported(side == null ? main.suit() : side, friend) ? 2 : 1;
      // 주력의 여러 상위를 지우는 데 특수카드가 모두 필요하면 상대 입찰만으로
      // 그 프렌드가 다른 문양의 물패까지 처리한다고 가정하지 않는다.
      if (nt && help > 1 && main.blockers() >= 2 && main.tops() == 0
          && (sides.stream().anyMatch(line -> line.blockers() >= 2 && line.hasWater())
              || view.contract().points() >= 16 && view.contract().points() < Bid.MAX_POINTS
                  && main.size() > kept.size() / 2
                  && spendsMightyOnSide(true, main.suit(), route, friend, first, second))) {
        help = 1;
      }
      int losses = loose + (route == Route.JOKER_LOSS ? 1 : 0);
      for (var line : sides) {
        if (line.developable() && (line.suit() == side || route == Route.SPECIAL
            || route == Route.SIDE_ENTRY)) {
          losses -= Math.min(line.loose(), line.promoted());
        }
      }
      int controls = (mighty ? 1 : 0) + (joker ? 1 : 0);
      int entry = route == Route.CONCEDE || route == Route.ONE_TRICK_SHEDDING ? 1 : 0;
      int uncovered = Math.max(0, main.blockers() - (route == Route.MIGHTY_SIDE_RESOLUTION ? 0 : Math.max(0, controls - entry)));
      int sideLosses = losses;
      // A completed line absorbs the low entry and at most one other water.
      int relief = route == Route.ONE_TRICK_SHEDDING ? 2 : route == Route.NO_TRUMP_TOSS ? 1 : help;
      losses = Math.max(0, losses + uncovered - relief);
      // A distribution risk affects discard preference, not contract legality or the
      // hard loss allowance. Keep the risky plan in the paired settlement comparison.
      boolean specialFriend = friend instanceof CardFriend f
          && (f.card() instanceof Joker || f.card().equals(Rules.mighty(trump)));
      // 부기루 상위를 프렌드가 잡아야 하는 수순은 같은 특수카드로 기루를 돌릴 수 없다.
      boolean coversSide = side != null && side != main.suit()
          && (lines.get(side.ordinal()).blockers() > 0
              || spendsMightyOnSide(nt, main.suit(), route, friend, first, second));
      int sweeps = route == Route.MIGHTY_SIDE_RESOLUTION ? 0 : Math.max(0, controls - entry) + (specialFriend && !coversSide ? 1 : 0);
      int projectedLosses = (nt || main.tops() > 0) && main.exposedContinuation(sweeps)
          ? Math.max(losses, Math.max(0, sideLosses - help) + 1) : losses;
      SuitedReturnPressure returnPressure = route == Route.NAMED_KING_ENTRY && !nt
          ? SuitedReturnPressure.forOutside(main.outside().size()) : null;
      // Count the named friend entry once on the side. The two controls are
      // reserved for main rounds, not double-counted as side recoveries.
      int namedSideConcessions = Math.max(0, sideLosses - 1);
      int namedMainConcessions = returnPressure == null ? 0 : returnPressure.expectedConcessions(controls);
      boolean trialOnReturn = returnPressure != null && returnPressure.friendMayReturn() > 0
          && namedMainConcessions <= 1 && namedSideConcessions <= 1;
      if (returnPressure != null && returnPressure.friendMayReturn() > 0)
        projectedLosses = namedMainConcessions + namedSideConcessions;
      for (var bid : bids) {
        if (route == Route.MIGHTY_SIDE_RESOLUTION && bid.points() == Bid.MAX_POINTS) continue;
        if (route == Route.JOKER_LOSS && !NoTrumpSoloPlan.supports(bid)) {
          continue;
        }
        if ((route == Route.HANDOFF || route == Route.TWO_SUITS) && !bid.equals(view.contract())) {
          continue;
        }
        if (!SuitedFullAdmission.allows(view.contract(), bid, kept, buried)) continue;
        if (route == Route.HANDOFF && !bid.equals(view.contract())) continue;
        if ((route == Route.ONE_TRICK_SHEDDING || route == Route.NO_TRUMP_TOSS) && bid.points() < 15) continue;
        if (route == Route.NAMED_KING_ENTRY && nt && bid.points() < 18) continue;
        // 풀노에서 사이드 K를 즉시 승격해 주력으로 돌아와야 하면 A 보유자를 지정한다.
        // 다른 자리가 초구를 따면 외부 A가 남고 주력 반환 신호도 달라진다.
        if (nt && bid.points() == Bid.MAX_POINTS && route == Route.FIRST_TRICK && side != null) {
          var entryLine = lines.get(side.ordinal());
          if (entryLine.high().rank() == Rank.KING && entryLine.blockers() == 1) {
            continue;
          }
        }
        int allowance = bid.points() == 20 ? 0 : Math.max(1, 18 - bid.points());
        int contestedFloor = SuitedFullAdmission.contestedRecoveryFloor(view.contract(), bid,
            view.self(), view.auction(), main, controls,
            route == Route.RECOVER || route == Route.SPECIAL || route == Route.SIDE_ENTRY
                || route == Route.LEAD_RUN || route == Route.DEVELOP);
        if (contestedFloor > allowance) continue;
        // 기루 전환으로 새 마이티가 생기면 부기루 승격과 회수를 함께 시험한다.
        boolean newMighty =
            !nt && mighty && !Rules.mighty(view.contract().trump()).equals(Rules.mighty(trump))
                && main.blockers() <= 1 && route == Route.DEVELOP && bid.equals(bids.get(0))
                && sides.stream()
                .anyMatch(l -> l.suit() == side && l.developable() && main.size() >= l.size());
        // A long trump line can ruff the opponents' side leads after losing control.
        // Keep its lowest legal contract for settlement against the current NT plan.
        boolean trumpFallback = !nt && view.contract().trump() == Trump.NO_TRUMP
            && bid.equals(bids.get(0)) && bid.points() < Bid.MAX_POINTS
            && route == Route.SPECIAL && side == null && main.low().equals(second)
            && main.size() > kept.size() / 2 && controls == 1
            && friend instanceof CardFriend target
            && target.card().equals(mighty ? Joker.INSTANCE : Rules.mighty(trump))
            && losses == allowance + 1;
        // Ordinary stoppers still block the trump run. They do not eliminate
        // the recovery value of two voids. Admit one lowest-legal suited plan
        // to settlement comparison, with no structural credit for future ruffs.
        boolean compareRuffInsurance = Boolean.getBoolean(WEAK_NO_TRUMP_RUFF_ALTERNATIVE)
            && !nt && view.contract().trump() == Trump.NO_TRUMP && view.contract().points() >= 16
            && bid.equals(bids.get(0)) && bid.points() <= 18
            && route == Route.SPECIAL && side == null && main.low().equals(second)
            && main.size() > kept.size() / 2 && main.tops() == 0 && main.blockers() >= 3
            && sides.size() == 1 && sideTop != null
            && joker && !mighty && !view.hand().contains(Rules.mighty(Trump.NO_TRUMP))
            && friend.equals(new CardFriend(Rules.mighty(trump)));
        boolean speculativeReturn = route == Route.TRUMP_RETURN || trialOnReturn
            && (bid.points() < Bid.MAX_POINTS || namedSideConcessions == 0);
        boolean trialToss = route == Route.NO_TRUMP_TOSS && bid.points() < Bid.MAX_POINTS
            && sideLosses <= 3; // Admission to trial, not credit for unobserved friend winners.
        boolean recoveryAlternative = losses > allowance && !compareRuffInsurance
            && !newMighty && !trumpFallback && !speculativeReturn && !trialToss
            && WeakNoTrumpRecoveryAlternatives.admits(view.contract(),bid,bids.get(0),kept,buried,
                lines,main,route,side,friend,first,second);
        if (losses > allowance && !bid.equals(view.contract()) && !newMighty && !trumpFallback
            && !speculativeReturn && !trialToss && !compareRuffInsurance && !recoveryAlternative) continue;
        if (bid.points() == 20 && !speculativeReturn && (route == Route.CONCEDE || losses > 0
            || main.tops() == 0 && main.blockers() > 1 && !main.developable())) continue;
        if (bid.points() == 20 && returnPressure != null && !speculativeReturn
            && !bid.equals(view.contract())) continue;
        // 주력에서 특수 카드를 요청하면 별도 물패까지 맡길 수 없다.
        if (prune && bid.points() == 20 && !bid.equals(view.contract())) {
          if (route == Route.RECOVER || (route == Route.SPECIAL || route == Route.SIDE_ENTRY)
              && sideLosses > 0) {
            continue;
          }
          if (route == Route.CALL_JOKER && sideLosses > (main.suit() == gun.suit() ? 0 : 1)) {
            continue;
          }
          // 초구 물패를 특수 프렌드가 받아 줄 근거가 없는 경우.
          if ((route == Route.VOID || route == Route.DEVELOP) && !supported(side, friend)) {
            continue;
          }
        }
        var cleared = route == Route.SIDE_ENTRY && side == null
            ? lines.stream().filter(l -> l.size() == 0).map(DiscardLine::suit)
            .collect(java.util.stream.Collectors.toUnmodifiableSet())
            : Set.<Suit>of();
        var key = new Purpose(bid, main.suit(), route, side, friend, cleared);
        var plan = new PreparationPlan(bid, buried, friend, route.name(),
            Optional.of(first), Optional.ofNullable(second));
        int pricedLosses = riskyNoTrump
            ? Math.max(1, projectedLosses) : projectedLosses;
        var candidate = new Candidate(key, plan, call, lines, help, Math.max(pricedLosses, contestedFloor),
            buried.stream().mapToInt(Card::points).sum(), tops, main.outside().size(), recoveryAlternative);
        result.merge(key, candidate, (old, next) -> prefer(next, old) ? next : old);
        alternatives.consider(candidate);
        if (!sampled && !nt && bid.equals(view.contract())
            && (route == Route.SPECIAL || route == Route.LEAD_RUN || route == Route.DEVELOP)
            && protectedSideRun(candidate) >= 2) {
          sideKeep.merge(key, candidate, (old, next) -> protectedSideRun(next) > protectedSideRun(old)
              || protectedSideRun(next) == protectedSideRun(old) && prefer(next, old) ? next : old);
        }
      }
    }
  }

  private static boolean weakMainSideInvitation(Candidate c) {
    var primary = main(c);
    var plan = c.plan();
    return plan.contract().trump() == Trump.NO_TRUMP
        && plan.contract().points() >= 16 && plan.contract().points() < Bid.MAX_POINTS
        && primary.size() > 5 && primary.tops() == 0 && primary.blockers() >= 2
        && plan.openingLead().filter(first -> spendsMightyOnSide(true, primary.suit(),
            c.purpose().route(), plan.friend(), first, plan.secondLead().orElse(null))).isPresent();
  }

  // A vulnerable direct side invitation spends the friend in the led suit.
  // Even if an ace remains there, the Mighty has not drawn a main-suit card.
  static boolean spendsMightyOnSide(boolean noTrump, Suit primary, Route route,
      FriendSelection friend, StandardCard first, StandardCard second) {
    return noTrump && (route == Route.DEVELOP || route == Route.RECOVER || route == Route.MIGHTY_SIDE_RESOLUTION)
        && friend.equals(new CardFriend(Rules.mighty(Trump.NO_TRUMP)))
        && second == null && first.suit() != primary
        && (first.points() == 0 || route == Route.MIGHTY_SIDE_RESOLUTION);
  }

  private static DiscardLine main(Candidate c) {
    return c.lines().stream().filter(l -> l.suit() == c.purpose().primary()).findFirst()
        .orElseThrow();
  }

  // 서로 다른 운영은 합산 점수로 줄 세우지 않는다. 같은 목적 안에서만 비교한다.
  private static boolean prefer(Candidate next, Candidate old) {
    if (next.requiresPairedRecovery() != old.requiresPairedRecovery())
      return !next.requiresPairedRecovery();
    var a = main(next);
    var b = main(old);
    var route = next.purpose().route();
    if (next.estimatedLosses() != old.estimatedLosses()) {
      return next.estimatedLosses() < old.estimatedLosses();
    }
    if (route == Route.DRAW_MIGHTY) {
      int control = Double.compare(drawControl(next), drawControl(old));
      if (control != 0) return control > 0;
    }
    if (route == Route.SIDE_ENTRY && next.purpose().side() != null
        && next.buriedPoints() == old.buriedPoints() && a.held().equals(b.held())) {
      // 같은 주력과 지원 계획이라면 사이드 A로 정리할 수 있는 물패를 먼저 남긴다.
      var entry = next.purpose().side().ordinal();
      int x = next.lines().get(entry).loose(), y = old.lines().get(entry).loose();
      if (x != y) {
        return x > y;
      }
    }
    if (route == Route.CALL_JOKER && next.purpose().side() == a.suit()
        && next.recoveryTops() != old.recoveryTops()) {
      return next.recoveryTops() > old.recoveryTops();
    }
    if (route == Route.RUN) {
      int sureA = a.tops() + next.recoveryTops(), sureB = b.tops() + old.recoveryTops();
      if (sureA != sureB) {
        return sureA > sureB;
      }
    }
    if (route == Route.CALL_TOP && next.purpose().side() == null
        && a.runAfterSupport() != b.runAfterSupport()) {
      return a.runAfterSupport() > b.runAfterSupport();
    }
    if (route == Route.CALL_TOP && next.purpose().side() == null
        && a.loose() != b.loose()) {
      return a.loose() < b.loose();
    }
    if (a.size() != b.size()) {
      return a.size() > b.size();
    }
    if (next.recoveryTops() != old.recoveryTops()) {
      return next.recoveryTops() > old.recoveryTops();
    }
    if (!a.held().equals(b.held()) && next.plan().friend() instanceof CardFriend) {
      int risk = Double.compare(next.residualRisk(), old.residualRisk());
      if (risk != 0) {
        return risk < 0;
      }
    }
    if (route == Route.LEAD_RUN) {
      var suit = next.purpose().side();
      var runA = next.lines().get(suit.ordinal());
      var runB = old.lines().get(suit.ordinal());
      if (runA.developable() && runB.developable() && runA.size() != runB.size()) {
        return runA.size() > runB.size();
      }
      int longestA = longestWeakSide(next);
      int longestB = longestWeakSide(old);
      if (longestA != longestB) {
        return longestA < longestB;
      }
    }
    if (route == Route.SPECIAL) {
      int weakA = stranded(next), weakB = stranded(old);
      if (weakA != weakB) {
        return weakA < weakB;
      }
    }
    if (next.buriedPoints() != old.buriedPoints()) {
      return next.buriedPoints() > old.buriedPoints();
    }
    if (next.buriedPoints() != old.buriedPoints()) return next.buriedPoints() > old.buriedPoints();
    if (route == Route.ONE_TRICK_SHEDDING) {
      int low = next.plan().secondLead().orElseThrow().rank().value();
      int other = old.plan().secondLead().orElseThrow().rank().value();
      if (low != other) return low < other;
    }
    if (route == Route.CONCEDE) {
      int low = next.plan().openingLead().orElseThrow().rank().value();
      int other = old.plan().openingLead().orElseThrow().rank().value();
      if (low != other) {
        return low < other;
      }
    }
    // 운영이 같다면 낮은 일반 카드부터 묻는다.
    var first = buriedRanks(next);
    var second = buriedRanks(old);
    for (int i = 0; i < first.length; i++) {
      if (first[i] != second[i]) {
        return first[i] < second[i];
      }
    }
    return false;
  }

  private static boolean preferablePromotion(Candidate a, Candidate b) {
    int establishedA = a.recoveryTops() + main(a).tops();
    int establishedB = b.recoveryTops() + main(b).tops();
    if (establishedA != establishedB) return establishedA > establishedB;
    var aMain = main(a);
    var bMain = main(b);
    if (aMain.runAfterSupport() != bMain.runAfterSupport())
      return aMain.runAfterSupport() > bMain.runAfterSupport();
    if (a.outsidePrimary() != b.outsidePrimary()) return a.outsidePrimary() < b.outsidePrimary();
    for (int i = 0; i < Math.min(aMain.size(), bMain.size()); i++) {
      int difference = aMain.held().get(i).rank().value() - bMain.held().get(i).rank().value();
      if (difference != 0) return difference > 0;
    }
    return prefer(a, b);
  }

  private static int stranded(Candidate candidate) {
    return candidate.lines().stream()
        .filter(line -> line.suit() != candidate.purpose().primary())
        .filter(line -> !line.developable())
        .filter(line -> line.tops() == 0 || line.tops() == 1
            && candidate.plan().openingLead().filter(c -> c.suit() == line.suit()).isPresent())
        .mapToInt(DiscardLine::loose).sum();
  }

  private static int longestWeakSide(Candidate candidate) {
    return candidate.lines().stream()
        .filter(line -> line.suit() != candidate.purpose().primary() && !line.developable())
        .mapToInt(DiscardLine::loose).max().orElse(0);
  }

  private static int[] buriedRanks(Candidate c) {
    return c.plan().discarded().stream().mapToInt(ca -> ((StandardCard) ca).rank().value()).sorted()
        .toArray();
  }
}
