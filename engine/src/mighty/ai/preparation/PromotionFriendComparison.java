package mighty.ai.preparation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.CancellationException;
import java.util.logging.Logger;
import mighty.ai.evaluation.PairedSettlementComparison;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.play.RulePlayPolicy;
import mighty.application.round.RoundService;
import mighty.game.GamePhase;
import mighty.game.Seat;
import mighty.game.TrickNumber;
import mighty.game.action.JokerLead;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.PublicBid;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.DiscardView;
import mighty.game.round.ChipEvaluation;
import mighty.game.round.RoundState;
import mighty.game.rule.LegalActionContext;
import mighty.game.rule.LegalActions;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicTrick;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** Experimental paired comparison of joint opening and friend plans after discard selection. */
final class PromotionFriendComparison {
  static final String FLAG = "mighty.ai.promotionFriend";
  static final String DEVELOPMENT = mighty.ai.PersonalStrategyDefaults.D19;
  private static final CardFriend JOKER_FRIEND = new CardFriend(Joker.INSTANCE);
  private static final int SCREEN_PAIRS = 10;
  private static final int CONFIRM_PAIRS = 32;
  private static final long DEFAULT_BUDGET_MILLIS = 8_000L;
  private static final int EARLY_TRICKS = 6;
  private static final int RECOVERY_TRICKS = 2;
  private static final Logger TRACE = Logger.getLogger("mighty.ai.contract");

  private PromotionFriendComparison() {}

  static PreparationPlan refine(DiscardView view, PreparationPlan baseline) {
    return refine(view, baseline, true);
  }

  static PreparationPlan refine(DiscardView view, PreparationPlan baseline, boolean allowTrials) {
    var preferred = preferLowOpening(view, baseline);
    if (!allowTrials || !Boolean.parseBoolean(System.getProperty(FLAG, "true"))) return preferred;
    long budgetMillis = Math.max(0L,
        Math.min(30_000L, Long.getLong(FLAG + ".budgetMillis", DEFAULT_BUDGET_MILLIS)));
    var developmentBase=developmentBase(view,baseline,preferred);
    if (developmentEligible(view, developmentBase)) {
      return developmentStudy(view, developmentBase, false, budgetMillis * 1_000_000L)
          .map(DevelopmentStudy::selected).orElse(developmentBase);
    }
    return study(view, preferred, SCREEN_PAIRS, CONFIRM_PAIRS, budgetMillis * 1_000_000L)
        .map(Study::selected).orElse(preferred);
  }

  static PreparationPlan preferLowOpening(DiscardView view, PreparationPlan baseline) {
    var trump = baseline.contract().trump();
    var seen = view.hand();
    var mighty = Rules.mighty(trump);
    var kept = retained(seen, baseline);
    if (trump == Trump.NO_TRUMP || !view.contract().equals(baseline.contract()) || seen.contains(Joker.INSTANCE)
        || !kept.contains(mighty) || baseline.friend() == SpecialFriend.NONE
        || kept.stream().noneMatch(card -> isTrump(card, trump))) return baseline;
    var openings = ordinaryOpenings(kept, trump);
    if (baseline.openingLead().filter(lead -> openings.contains(lead)
        && certainOpening(seen, trump, lead)).isPresent()) return baseline;
    // Do not spend a retained Mighty merely to manufacture a safe opening.
    // It is already an entry in the low-lead plan.
    if (openings.stream().anyMatch(lead -> !lead.equals(mighty)
        && certainOpening(seen, trump, lead))) return baseline;

    var promotionOpening = alternatives(seen, baseline).stream()
        .filter(option -> JOKER_FRIEND.equals(option.plan().friend()))
        .sorted(Comparator.<Candidate>comparingInt(option -> option.promoted().size()).reversed()
            .thenComparing(option -> !option.plan().openingLead().equals(baseline.openingLead()))
            .thenComparingInt(option -> option.plan().openingLead().orElseThrow().rank().value())
            .thenComparing(option -> option.plan().openingLead().orElseThrow().toCode()))
        .map(option -> option.plan().openingLead().orElseThrow()).findFirst();
    var low = promotionOpening.or(() -> openings.stream()
        .filter(lead -> !trump.matches(lead.suit()) && lead.points() == 0
            && !lead.equals(mighty) && !lead.equals(Rules.gun(trump)))
        .min(Comparator.comparing((StandardCard lead) -> !baseline.openingLead().filter(lead::equals).isPresent())
            .thenComparingInt(lead -> lead.rank().value()).thenComparing(Card::toCode)));
    return low.map(lead -> {
      if (JOKER_FRIEND.equals(baseline.friend()) && baseline.secondLead().isEmpty()
          && baseline.openingLead().filter(lead::equals).isPresent()) return baseline;
      return new PreparationPlan(baseline.contract(), baseline.discarded(), JOKER_FRIEND,
          "No secure opening: retain Mighty and lead low with Joker friend.", Optional.of(lead));
    }).orElse(baseline);
  }

  // D19 compares actual legal partnerships, not a prescribed trick sequence.
  private static final int FAST_PAIRS = 3;
  private static final long FAST_NANOS = 250_000_000L;
  private record DevelopmentKey(List<Card> seen, PreparationPlan base,List<PublicBid> auction,
      ChipEvaluation.Frame ledger, java.util.Map<String,String> options) {}
  private static final java.util.Map<DevelopmentKey,PreparationPlan> DEVELOPMENT_CACHE =
      new java.util.concurrent.ConcurrentHashMap<>();

  static boolean developmentEligible(DiscardView view, PreparationPlan preferred) {
    if (!mighty.ai.PersonalStrategyDefaults.enabled(DEVELOPMENT)
        || !Boolean.parseBoolean(System.getProperty(FLAG,"true"))
        || view.mode()!=mighty.game.GameMode.FIVE_PLAYER
        || !view.contract().equals(preferred.contract())
        || preferred.contract().trump()==Trump.NO_TRUMP
        || preferred.friend()==SpecialFriend.NONE || preferred.secondLead().isPresent()
        || view.hand().contains(Joker.INSTANCE)) return false;
    var frame=ChipEvaluation.current();
    if(frame!=null && frame.table().active().size()!=5) return false;
    var trump=preferred.contract().trump();
    var kept=retained(view.hand(),preferred);
    if(!kept.contains(Rules.mighty(trump))) return false;
    // A cashable ordinary side top is a different family, even if it can be
    // ruffed in an extreme deal. The Mighty is deliberately not such a top.
    for(var suit:Suit.values()) if(!trump.matches(suit)
        && DiscardLine.analyze(suit,trump,kept,preferred.discarded()).tops()>0) return false;
    return developmentOpening(view,preferred).isPresent();
  }

  private static Optional<StandardCard> developmentOpening(DiscardView view,PreparationPlan base) {
    return alternatives(view.hand(),base).stream()
        .filter(c->JOKER_FRIEND.equals(c.plan().friend()))
        .sorted(Comparator.<Candidate>comparingInt(c->c.promoted().size()).reversed()
            .thenComparing(c->!c.plan().openingLead().equals(base.openingLead()))
            .thenComparingInt(c->c.plan().openingLead().orElseThrow().rank().value())
            .thenComparing(c->c.plan().openingLead().orElseThrow().toCode()))
        .flatMap(c->c.plan().openingLead().stream()).findFirst();
  }
  static PreparationPlan developmentBase(DiscardView view,PreparationPlan baseline,PreparationPlan preferred) {
    // The earlier structural/settlement stage may already have selected FIRST
    // or the named blocker. Do not reset a valid paired arm to Joker just
    // because a subsequent optional comparison is incomplete.
    if (!developmentEligible(view,preferred) || baseline.openingLead().isEmpty()) return preferred;
    var group=developmentGroup(view.hand(),baseline,baseline.openingLead().orElseThrow());
    return group.stream().anyMatch(c->samePlay(baseline,c.plan()))
        ? baseline.withExactFriend() : preferred;
  }
  static PreparationPlan refineSampled(DiscardView view, PreparationPlan baseline) {
    var preferred=preferLowOpening(view,baseline);
    return chooseSampledDevelopment(view,developmentBase(view,baseline,preferred));
  }

  static PreparationPlan chooseSampledDevelopment(DiscardView view,PreparationPlan preferred) {
    if(!developmentEligible(view,preferred))return preferred;
    var key=new DevelopmentKey(view.hand().stream().sorted(Comparator.comparing(Card::toCode)).toList(),
        preferred,view.auction(),ChipEvaluation.cacheKey(),mighty.ai.evaluation.EvaluationOptions.snapshot());
    var cached=DEVELOPMENT_CACHE.get(key);
    if(cached!=null)return cached;
    var result=developmentStudy(view,preferred,true,FAST_NANOS);
    if(result.isEmpty())return preferred; // never promote on an incomplete pair
    if(DEVELOPMENT_CACHE.size()>512)DEVELOPMENT_CACHE.clear();
    DEVELOPMENT_CACHE.putIfAbsent(key,result.get().selected());
    return result.get().selected();
  }

  record DevelopmentStudy(PreparationPlan selected,int pairs,List<PreparationPlan> plans,List<Metrics> scores) {}

  static List<Candidate> developmentGroup(List<Card> seen, PreparationPlan base, StandardCard lead) {
    var route=promotion(seen,base,lead);
    if(route.isEmpty())return List.of();
    var opt=route.orElseThrow();
    var joker=opt.withPlan(opt.plan().withExactFriend());
    var first=opt.withPlan(plan(base,lead,true).withExactFriend());
    var named=opt.withPlan(new PreparationPlan(base.contract(),base.discarded(),
        new CardFriend(opt.blocker()),"D19: compare named development honor",Optional.of(lead)).withExactFriend());
    return List.of(joker,first,named);
  }

  static Optional<DevelopmentStudy> developmentStudy(DiscardView view,PreparationPlan preferred,
      boolean quick,long budgetNanos) {
    long start=System.nanoTime();
    if(!developmentEligible(view,preferred)||outOfTime(start,budgetNanos))return Optional.empty();
    var sim=new Simulation(view,preferred);
    var lead=developmentOpening(view,preferred).orElseThrow();
    var base=new Arm(preferred,preferred.openingLead().flatMap(opening->promotion(view.hand(),preferred,opening)));
    var arms=new ArrayList<Arm>();arms.add(base);
    // Nested lightweight decisions price only the preferred structural lead;
    // live can screen other viable directions on the same sample.
    var leads=quick?List.of(lead):alternatives(view.hand(),preferred).stream()
        .flatMap(c->c.plan().openingLead().stream()).distinct().toList();
    for(var opening:leads)for(var candidate:developmentGroup(view.hand(),preferred,opening))
      addIfDifferent(arms,candidate);
    if(arms.size()<2)return Optional.empty();
    int pairs=quick?FAST_PAIRS:SCREEN_PAIRS;
    var screen=draws(sim.unseen(),sim.key(),"D19-screen",pairs);
    var sampled=sample(sim,arms,screen,start,budgetNanos,true);
    if(sampled.isEmpty())return Optional.empty();
    if(quick)return Optional.of(selectDevelopment(arms,sampled.get(),pairs));
    int best=0;
    for(int i=1;i<arms.size();i++)
      if(compareScreen(sampled.get().get(i),sampled.get().get(best))>0)best=i;
    var chosenLead=arms.get(best).plan().openingLead().filter(opening->promotion(view.hand(),preferred,opening).isPresent()).orElse(lead);
    var finalists=new ArrayList<Arm>();finalists.add(base);
    for(var candidate:developmentGroup(view.hand(),preferred,chosenLead))addIfDifferent(finalists,candidate);
    var confirmation=draws(sim.unseen(),sim.key(),"D19-confirm",CONFIRM_PAIRS+SCREEN_PAIRS)
        .stream().filter(pool->!screen.contains(pool)).limit(CONFIRM_PAIRS).toList();
    if(confirmation.size()!=CONFIRM_PAIRS)return Optional.empty();
    return sample(sim,finalists,confirmation,start,budgetNanos,true)
        .map(list->selectDevelopment(finalists,list,CONFIRM_PAIRS));
  }

  private static DevelopmentStudy selectDevelopment(List<Arm> arms,List<List<Trial>> trials,int pairs) {
    int best=0;
    for(int i=1;i<arms.size();i++){
      if(!developmentGain(trials.get(0),trials.get(i),pairs))continue;
      if(compareScreen(trials.get(i),trials.get(best))>0)best=i;
    }
    var chosen=arms.get(best).plan();
    if(best!=0)chosen=chosen.withExactFriend();
    var summary=new DevelopmentStudy(chosen,pairs,arms.stream().map(Arm::plan).toList(),
        trials.stream().map(PromotionFriendComparison::metrics).toList());
    TRACE.fine(()->"D19_DEVELOPMENT_FRIEND "+summary);
    return summary;
  }

  static boolean developmentGain(List<Trial> baseline,List<Trial> alternative,int pairs) {
    if(pairs<3||baseline.size()!=pairs||alternative.size()!=pairs)return false;
    var old=metrics(baseline);var newer=metrics(alternative);
    // Joker friend has zero enemy-Joker interruptions by definition. A
    // first-trick friend can profitably accept that risk; do not compare a
    // route-specific resource count as if it were an extra contract failure.
    if(newer.severeFailures()>old.severeFailures())return false;
    int gain=0,best=0;
    for(int i=0;i<pairs;i++){
      int delta=alternative.get(i).settlement()-baseline.get(i).settlement();
      gain+=delta;best=Math.max(best,delta);
    }
    // An improvement must survive removal of its most favourable pair.
    // The exact sequence of A removal or promotion is diagnostic, not a veto.
    return gain>best;
  }

  static boolean certainOpening(List<Card> seen, Trump trump, StandardCard lead) {
    var action = new StandardPlay(lead, false);
    var conditions = Rules.conditionsFor(trump, new TrickNumber(1), action);
    int openingStrength = Rules.strength(lead, conditions);
    // At preparation, no opponent is known to have any given lead suit. A higher
    // off-suit trump can ruff on a legal void; do not mistake a side Ace for a lock.
    return DeckFactory.create().stream().filter(card -> !seen.contains(card))
        .noneMatch(card -> Rules.strength(card, conditions) > openingStrength);
  }

  private static List<StandardCard> ordinaryOpenings(List<Card> kept, Trump trump) {
    return LegalActions.legalActions(new LegalActionContext(kept, trump, new TrickNumber(1), List.of()))
        .stream().filter(StandardPlay.class::isInstance).map(StandardPlay.class::cast)
        .filter(action -> !action.call()).map(StandardPlay::card).toList();
  }


  record Candidate(PreparationPlan plan, StandardCard blocker, List<StandardCard> promoted) {
    Candidate {
      promoted = List.copyOf(promoted);
    }

    Candidate withPlan(PreparationPlan replacement) {
      return new Candidate(replacement, blocker, promoted);
    }
  }

  private record Arm(PreparationPlan plan, Optional<Candidate> route) {}

  record Metrics(double mean, long routes, long severeFailures, long jokerInterruptions,
      long quickRecoveries) {}

  record Study(PreparationPlan selected, PreparationPlan finalist,
      int screened, int confirmed, Metrics baseline, Metrics alternative,
      Metrics sameOpeningJoker, Metrics sameOpeningFirst) {}

  static Optional<Candidate> candidate(List<Card> seen, PreparationPlan baseline) {
    if (!JOKER_FRIEND.equals(baseline.friend()) || baseline.openingLead().isEmpty()
        || baseline.secondLead().isPresent()) return Optional.empty();
    var lead = baseline.openingLead().orElseThrow();
    return promotion(seen, baseline, lead)
        .map(route -> route.withPlan(plan(baseline, lead, true)));
  }

  static List<Candidate> alternatives(List<Card> seen, PreparationPlan baseline) {
    var trump = baseline.contract().trump();
    if (trump == Trump.NO_TRUMP || seen.contains(Joker.INSTANCE)) return List.of();
    var kept = retained(seen, baseline);
    if (!kept.contains(Rules.mighty(trump))) return List.of();
    var legal = LegalActions.legalActions(new LegalActionContext(kept, trump, new TrickNumber(1), List.of()));
    var options = new ArrayList<Candidate>();
    for (var suit : Suit.values()) {
      legal.stream().filter(StandardPlay.class::isInstance).map(StandardPlay.class::cast)
          .filter(action -> !action.call() && action.card().suit() == suit)
          .map(StandardPlay::card)
          .sorted(Comparator.comparingInt(card -> card.rank().value()))
          .map(lead -> promotion(seen, baseline, lead))
          .flatMap(Optional::stream).findFirst().ifPresent(route -> {
            var lead = route.plan().openingLead().orElseThrow();
            options.add(route);
            options.add(route.withPlan(plan(baseline, lead, true)));
          });
    }
    return List.copyOf(options);
  }

  private static List<Card> retained(List<Card> seen, PreparationPlan baseline) {
    return seen.stream().filter(card -> !baseline.discarded().contains(card)).toList();
  }

  private static PreparationPlan plan(PreparationPlan baseline, StandardCard lead, boolean first) {
    return new PreparationPlan(baseline.contract(), baseline.discarded(),
        first ? SpecialFriend.FIRST_TRICK : JOKER_FRIEND,
        "Paired low-side promotion comparison", Optional.of(lead));
  }

  private static Optional<Candidate> promotion(
      List<Card> seen, PreparationPlan baseline, StandardCard lead) {
    var trump = baseline.contract().trump();
    if (trump == Trump.NO_TRUMP || seen.contains(Joker.INSTANCE)) return Optional.empty();
    var mighty = Rules.mighty(trump);
    if (trump.matches(lead.suit()) || lead.points() != 0
        || lead.equals(mighty) || lead.equals(Rules.gun(trump))) return Optional.empty();
    var kept = retained(seen, baseline);
    if (!kept.contains(mighty) || !kept.contains(lead)) return Optional.empty();
    if (kept.stream().noneMatch(card -> isTrump(card, trump))) return Optional.empty();
    var side = DiscardLine.analyze(lead.suit(), trump, kept, baseline.discarded());
    if (side.size() < 2 || side.blockers() != 1) return Optional.empty();
    var blocker = side.outside().get(0);
    var promoted = side.held().stream().limit(side.runAfterSupport())
        .filter(card -> !card.equals(lead) && card.points() > 0).toList();
    if (promoted.isEmpty()) return Optional.empty();
    return Optional.of(new Candidate(plan(baseline, lead, false), blocker, promoted));
  }

  static Optional<Study> study(DiscardView view, PreparationPlan baseline,
      int screenPairs, int confirmPairs, long budgetNanos) {
    long start = System.nanoTime();
    if (!view.contract().equals(baseline.contract()) || screenPairs < 2 || confirmPairs < 2
        || outOfTime(start, budgetNanos)) return Optional.empty();
    var options = alternatives(view.hand(), baseline);
    if (options.isEmpty()) return Optional.empty();
    var baselineArm = new Arm(baseline, baseline.openingLead()
        .flatMap(lead -> promotion(view.hand(), baseline, lead)));
    var screeningArms = new ArrayList<Arm>();
    screeningArms.add(baselineArm);
    options.stream().filter(option -> !samePlay(option.plan(), baseline))
        .map(option -> new Arm(option.plan(), Optional.of(option))).forEach(screeningArms::add);
    if (screeningArms.size() < 2) return Optional.empty();

    var current = new Simulation(view, baseline);
    var screeningDraws = draws(current.unseen(), current.key(), "screen", screenPairs);
    var confirmationDraws = draws(current.unseen(), current.key(), "confirm", screenPairs + confirmPairs)
        .stream().filter(pool -> !screeningDraws.contains(pool)).limit(confirmPairs).toList();
    if (confirmationDraws.size() != confirmPairs) return Optional.empty();

    var screening = sample(current, screeningArms, screeningDraws, start, budgetNanos);
    if (screening.isEmpty()) return Optional.empty();
    int best = 1;
    for (int i = 2; i < screeningArms.size(); i++) {
      if (compareScreen(screening.orElseThrow().get(i), screening.orElseThrow().get(best)) > 0) best = i;
    }
    var finalist = screeningArms.get(best);
    var opening = finalist.plan().openingLead();
    var joker = options.stream().filter(x -> JOKER_FRIEND.equals(x.plan().friend())
        && x.plan().openingLead().equals(opening)).findFirst().orElseThrow();
    var first = options.stream().filter(x -> x.plan().friend() == SpecialFriend.FIRST_TRICK
        && x.plan().openingLead().equals(opening)).findFirst().orElseThrow();
    var confirmationArms = new ArrayList<>(List.of(baselineArm));
    int jokerIndex = addIfDifferent(confirmationArms, joker);
    int firstIndex = addIfDifferent(confirmationArms, first);
    var holdout = sample(current, confirmationArms, confirmationDraws, start, budgetNanos);
    if (holdout.isEmpty()) return Optional.empty();
    var report = holdout.orElseThrow();
    var confirmedBaseline = report.get(0);
    var confirmedJoker = report.get(jokerIndex);
    var confirmedFirst = report.get(firstIndex);
    boolean preferFirst = firstIndex != 0
        && qualifies(confirmedBaseline, confirmedFirst, confirmPairs, false)
        && qualifies(confirmedJoker, confirmedFirst, confirmPairs, true);
    boolean preferJoker = jokerIndex != 0
        && qualifies(confirmedBaseline, confirmedJoker, confirmPairs, false);
    var result = new Study(preferFirst ? first.plan() : preferJoker ? joker.plan() : baseline,
        finalist.plan(), screenPairs, confirmPairs, metrics(confirmedBaseline),
        metrics(finalist.plan().friend() == SpecialFriend.FIRST_TRICK ? confirmedFirst : confirmedJoker),
        metrics(confirmedJoker), metrics(confirmedFirst));
    TRACE.fine(() -> "PROMOTION_FRIEND " + result);
    return Optional.of(result);
  }

  private static int addIfDifferent(List<Arm> arms, Candidate candidate) {
    for (int i = 0; i < arms.size(); i++) {
      if (samePlay(arms.get(i).plan(), candidate.plan())) return i;
    }
    arms.add(new Arm(candidate.plan(), Optional.of(candidate)));
    return arms.size() - 1;
  }

  static List<List<Card>> draws(List<Card> unseen, String key, String stage, int count) {
    var random = new Random((key + "|" + stage).hashCode());
    var result = new ArrayList<List<Card>>();
    for (int i = 0; i < count; i++) {
      var pool = new ArrayList<>(unseen);
      Collections.shuffle(pool, random);
      result.add(List.copyOf(pool));
    }
    return List.copyOf(result);
  }

  private static boolean samePlay(PreparationPlan a, PreparationPlan b) {
    return a.friend().equals(b.friend()) && a.openingLead().equals(b.openingLead())
        && a.secondLead().equals(b.secondLead());
  }

  private record Simulation(List<Card> kept, List<Card> unseen, String key, List<PublicBid> auction) {
    Simulation(DiscardView view, PreparationPlan plan) {
      this(retained(view.hand(), plan),
          DeckFactory.create().stream().filter(c -> !view.hand().contains(c)).toList(),
          "promotion|" + view.hand().stream().map(Card::toCode).sorted().toList(),
          DiscardCandidateComparison.relativeAuction(view.self(), view.auction()));
    }
  }

  private static Optional<List<List<Trial>>> sample(Simulation sim, List<Arm> arms,
      List<List<Card>> draws, long start, long budgetNanos) {
    return sample(sim,arms,draws,start,budgetNanos,false);
  }

  private static Optional<List<List<Trial>>> sample(Simulation sim, List<Arm> arms,
      List<List<Card>> draws, long start, long budgetNanos, boolean development) {
    var samples = arms.stream().map(arm -> new ArrayList<Trial>()).toList();
    var service = new RoundService(new RuleDiscardPolicy(), new RuleFriendPolicy(),
        new RulePlayPolicy()::chooseForContractTrial);
    try (var scoring = ChipEvaluation.synthetic()) {
      for (var pool : draws) {
        if (outOfTime(start, budgetNanos)) return Optional.empty();
        try (var allocation = ChipEvaluation.withDraw(pool, sim.key())) {
          for (int i = 0; i < arms.size(); i++) {
            var trial = play(service, arms.get(i), sim, pool, start, budgetNanos, development);
            if (trial.isEmpty()) return Optional.empty();
            samples.get(i).add(trial.orElseThrow());
          }
        }
      }
    }
    return Optional.of(samples.stream().map(List::copyOf).toList());
  }

  private static Optional<Trial> play(RoundService service, Arm arm, Simulation sim,
      List<Card> pool, long start, long budgetNanos, boolean development) {
    var plan = arm.plan();
    var round = PreparedRoundEvaluator.createRound(sim.kept(), plan.contract(), plan.discarded(), pool, sim.auction());
    var self = round.declarer();
    round.takeKitty(self);
    PreparedRoundEvaluator.resolvePreparation(round, plan);
    boolean solo = round.friendSelection().orElseThrow() == SpecialFriend.NONE;
    while (round.phase() == GamePhase.PLAY) {
      if (outOfTime(start, budgetNanos)) return Optional.empty();
      service.advance(round);
    }
    if (outOfTime(start, budgetNanos)) return Optional.empty();
    var result = round.result().orElseThrow();
    return Optional.of(new Trial(ChipEvaluation.projection(result, solo, self).immediate(),
        arm.route().filter(route -> development ? developmentCompleted(round, route) : routeCompleted(round, route)).isPresent(),
        result.teamPoints() <= plan.contract().points() - 10,
        recovery(round.history(), self, result.friend(), plan.contract().trump())));
  }

  private static boolean outOfTime(long start, long budget) {
    if (Thread.currentThread().isInterrupted()) throw new CancellationException();
    return System.nanoTime() - start >= budget;
  }

  static boolean routeCompleted(RoundState round, Candidate candidate) {
    var tricks = round.history();
    if (tricks.size() < 4) return false;
    var self = round.declarer();
    var first = tricks.get(0);
    var second = tricks.get(1);
    var trump = round.contract().trump();
    boolean firstRemovedBlocker =
        first.cards().stream().anyMatch(play -> play.action().card().equals(candidate.blocker()));
    boolean allyReturnedTrump = round.result().orElseThrow().friend().filter(first.winner()::equals).isPresent()
        && second.leader().equals(first.winner()) && isTrump(second.cards().get(0).action().card(), trump);
    boolean tookWithMighty = second.winner().equals(self) && second.cards().stream()
        .anyMatch(play -> play.seat().equals(self) && play.action().card().equals(Rules.mighty(trump)));
    if (!firstRemovedBlocker || !allyReturnedTrump || !tookWithMighty) return false;
    boolean drew = false;
    for (var trick : tricks.subList(2, tricks.size())) {
      if (!trick.leader().equals(self)) continue;
      var card = trick.cards().get(0).action().card();
      if (drew && trick.winner().equals(self) && candidate.promoted().contains(card)) return true;
      if (isTrump(card, trump)) drew = true;
    }
    return false;
  }

  static boolean developmentCompleted(RoundState round,Candidate candidate) {
    var history=round.history();if(history.isEmpty())return false;
    var self=round.declarer();var friend=round.result().orElseThrow().friend();
    var first=history.get(0);
    boolean blockerRemoved=first.cards().stream().anyMatch(p->p.action().card().equals(candidate.blocker()));
    boolean alliedEntry=friend.filter(first.winner()::equals).isPresent();
    boolean alliedRuff=alliedEntry&&first.cards().stream().filter(p->p.seat().equals(first.winner()))
        .anyMatch(p->isTrump(p.action().card(),round.contract().trump()));
    boolean developed=history.stream().skip(1).anyMatch(t->t.winner().equals(self)
        && t.cards().stream().anyMatch(p->p.seat().equals(self)&&candidate.promoted().contains(p.action().card())));
    boolean recovery=history.stream().skip(1).limit(4).anyMatch(t->t.winner().equals(self));
    boolean friendReturn=history.stream().skip(1).limit(3).anyMatch(t->friend.filter(t.leader()::equals).isPresent()
        && isTrump(t.cards().get(0).action().card(),round.contract().trump()));
    return developed && (blockerRemoved || recovery) || alliedRuff && friendReturn && recovery;
  }

  enum Recovery { NO_INTERRUPTION, QUICK, STALLED }

  static Recovery recovery(List<PublicTrick> tricks, Seat self, Optional<Seat> friend, Trump trump) {
    for (int i = 0; i < Math.min(tricks.size(), EARLY_TRICKS); i++) {
      var trick = tricks.get(i);
      var lead = trick.cards().get(0).action();
      boolean trumpTrick = isTrump(lead.card(), trump)
          || lead instanceof JokerLead joker && trump.matches(joker.declaredSuit());
      if (!trumpTrick || trick.winner().equals(self) || friend.filter(trick.winner()::equals).isPresent()
          || trick.cards().stream().noneMatch(
              play -> play.seat().equals(trick.winner()) && play.action().card() == Joker.INSTANCE)) continue;
      for (int j = i + 1; j <= i + RECOVERY_TRICKS && j < tricks.size(); j++) {
        if (tricks.get(j).winner().equals(self)) return Recovery.QUICK;
      }
      return Recovery.STALLED;
    }
    return Recovery.NO_INTERRUPTION;
  }

  private static boolean isTrump(Card card, Trump trump) {
    return card instanceof StandardCard ordinary && !card.equals(Rules.mighty(trump))
        && trump.matches(ordinary.suit());
  }

  record Trial(int settlement, boolean routeCompleted, boolean severeFailure, Recovery recovery) {
    Trial(int settlement, boolean routeCompleted, boolean severeFailure) {
      this(settlement, routeCompleted, severeFailure, Recovery.NO_INTERRUPTION);
    }
  }

  private static Metrics metrics(List<Trial> trials) {
    return new Metrics(trials.stream().mapToInt(Trial::settlement).average().orElseThrow(),
        trials.stream().filter(Trial::routeCompleted).count(),
        trials.stream().filter(Trial::severeFailure).count(),
        trials.stream().filter(t -> t.recovery() != Recovery.NO_INTERRUPTION).count(),
        trials.stream().filter(t -> t.recovery() == Recovery.QUICK).count());
  }

  private static int compareScreen(List<Trial> a, List<Trial> b) {
    var x = metrics(a);
    var y = metrics(b);
    int chips = Double.compare(x.mean(), y.mean());
    if (chips != 0) return chips;
    int stalls = Long.compare(y.jokerInterruptions() - y.quickRecoveries(),
        x.jokerInterruptions() - x.quickRecoveries());
    return stalls != 0 ? stalls : Long.compare(x.routes(), y.routes());
  }

  static boolean confirmed(List<Trial> baseline, List<Trial> alternative, int expectedPairs) {
    return qualifies(baseline, alternative, expectedPairs, true);
  }

  static boolean qualifies(List<Trial> baseline, List<Trial> alternative, int expectedPairs,
      boolean requireRouteGain) {
    if (expectedPairs < 2 || baseline.size() != expectedPairs || alternative.size() != expectedPairs) return false;
    var old = metrics(baseline);
    var newer = metrics(alternative);
    return (!requireRouteGain || newer.routes() > old.routes())
        && newer.severeFailures() <= old.severeFailures()
        && newer.jokerInterruptions() - newer.quickRecoveries()
            <= old.jokerInterruptions() - old.quickRecoveries()
        && PairedSettlementComparison.hasClearGain(
            baseline.stream().map(Trial::settlement).toList(),
            alternative.stream().map(Trial::settlement).toList());
  }

  static boolean compare(DiscardView view, PreparationPlan baseline, Candidate option,
      int pairs, long budgetNanos) {
    long start = System.nanoTime();
    if (outOfTime(start, budgetNanos)) return false;
    var sim = new Simulation(view, baseline);
    var samples = sample(sim, List.of(new Arm(baseline, Optional.of(option)),
        new Arm(option.plan(), Optional.of(option))), draws(sim.unseen(), sim.key(), "direct", pairs),
        start, budgetNanos);
    return samples.map(r -> confirmed(r.get(0), r.get(1), pairs)).orElse(false);
  }
}
