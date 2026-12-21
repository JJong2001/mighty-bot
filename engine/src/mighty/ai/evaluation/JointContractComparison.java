package mighty.ai.evaluation;

import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.function.LongSupplier;
import java.util.logging.Logger;
import mighty.ai.preparation.PreparationPlan;
import mighty.application.round.RoundService;
import mighty.game.GamePhase;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.SpecialFriend;
import mighty.game.round.*;
import mighty.game.setting.SettingProof;
import mighty.model.Card;

/** Bounded two-bank paired experiment. Never sees the actual opposing hands. */
final class JointContractComparison {
  private static final Logger TRACE = Logger.getLogger("mighty.ai.contract");
  private static final Seat DECLARER = new Seat(0);
  private static final int SCREEN = 4;
  private static final int CONFIRM = 8;
  private static final int EXTRA = 8;
  private static final int FINALISTS = 4;

  private JointContractComparison() {}

  static Optional<PreparationPlan> choose(List<Bid> history, List<Card> seen,
      PreparationPlan legacy, List<PreparationPlan> candidates, List<PublicBid> auction,
      RoundService cheap, RoundService live,
      LongSupplier clock, long deadline, PreparationReplayMemo memo) {
    if (history.isEmpty() || candidates.size() < 2) return Optional.empty();
    var current = history.get(history.size() - 1);
    var unknown = DeckFactory.create().stream().filter(c -> !seen.contains(c)).toList();
    var context = new Trial(history, seen, auction, unknown, clock, deadline, memo);
    var seenKey = seen.stream().map(Card::toCode).sorted().toList().toString();
    var traceStart = clock.getAsLong();
    var pool = new ArrayList<>(unknown);
    var viable = new ArrayList<Arm>();
    var compared = new LinkedHashSet<PreparationPlan>();
    compared.add(legacy);
    compared.addAll(candidates);
    var exactRoutes = new HashSet<PreparedRoundEvaluator.ResolvedPreparation>();
    boolean dedup = !Boolean.getBoolean("mighty.verification.disablePreparationDedup");
    try (var immediate = ChipEvaluation.roundOnly(); var virtual = ChipEvaluation.synthetic()) {
      for (var p : compared) {
        if (context.expired()) return timeout("resolve", 0);
        if (p.friend() instanceof mighty.game.friend.CardFriend named && seen.contains(named.card())) continue;
        var exact = p == legacy ? p : p.withExactFriend();
        var round = context.start(pool);
        try {
          var resolved = PreparedRoundEvaluator.resolvePreparation(round, exact);
          if (p != legacy && (!round.contract().equals(p.contract())
              || !round.friendSelection().orElseThrow().equals(p.friend()))) continue;
          if (p.openingLead().isPresent()) {
            var view = round.currentView();
            var legal = mighty.game.rule.LegalActions.legalActions(new mighty.game.rule.LegalActionContext(
                view.hand(), view.contract().trump(), view.trickNumber(), view.trick()));
            if (!legal.contains(new mighty.game.action.StandardPlay(p.openingLead().orElseThrow(),false))) continue;
          }
          if (dedup && !exactRoutes.add(resolved)) {
            memo.deduplicated();
            continue;
          }
          viable.add(new Arm(exact, resolved));
        } catch (IllegalArgumentException invalid) {
          TRACE.fine(() -> "E02 illegal route " + p.contract() + " " + invalid.getMessage());
        }
      }
      TRACE.fine(() -> "E02 admitted=" + viable.size() + "/" + compared.size()
          + " current=" + current + " ns=" + (clock.getAsLong() - traceStart));
      if (viable.size() < 2 || viable.get(0).plan != legacy
          || viable.stream().noneMatch(a -> a.plan.contract().equals(current))) return Optional.empty();
      var fallback = viable.get(0);
      int seed = seen.stream().map(Card::toCode).sorted().toList().hashCode();
      var loan = memo.loan(SCREEN);
      TRACE.fine(() -> "E03 screen source=" + (loan.isEmpty() ? "original" : "legacy-uniform")
          + " loan=" + loan.size());
      long screenStart=System.nanoTime();
      var screen = context.pairs(viable, SCREEN, cheap, new Random(seed ^ 0x384dec7), false, loan, seenKey);
      TRACE.fine(() -> "E04 stages jointScreenNs="+(System.nanoTime()-screenStart)+" pairs="+screen.count);
      if (screen.count < SCREEN) return timeout("screen", screen.count);
      var ranked = new ArrayList<>(viable);
      ranked.sort(Comparator.comparingDouble((Arm a) -> mean(screen.scores.get(a))).reversed());
      var protectedCurrent = ranked.stream().filter(a -> a.plan.contract().equals(current)).findFirst().orElseThrow();
      var finalists = new LinkedHashSet<Arm>();
      finalists.add(fallback);
      finalists.add(protectedCurrent);
      // Always compare the strongest different contract if there is one, even
      // when similar same-contract tactics dominate the tiny screen.
      ranked.stream().filter(a -> !a.plan.contract().equals(current)).findFirst().ifPresent(finalists::add);
      for (var a : ranked) if (finalists.size() < FINALISTS) finalists.add(a);
      TRACE.fine(() -> "E02 screen pairs=" + screen.count + " " + report(viable, screen));
      var list = List.copyOf(finalists);
      var confirmSeed = new Random(seed ^ 0x6ad43fd);
      long confirmStart=System.nanoTime();
      var confirm = context.pairs(list, CONFIRM, live, confirmSeed, true,List.of(),seenKey);
      TRACE.fine(() -> "E04 stages fullConfirmNs="+(System.nanoTime()-confirmStart)+" pairs="+confirm.count);
      if (confirm.count < CONFIRM) return timeout("confirm", confirm.count);
      var selected = winner(list, fallback, confirm);
      if (selected == fallback && list.stream().anyMatch(a ->
          a != fallback && mean(confirm.scores.get(a)) > mean(confirm.scores.get(fallback)))) {
        var extra = context.pairs(list, EXTRA, live, confirmSeed, true,List.of(),seenKey);
        if (extra.count == EXTRA) {
          confirm.append(extra);
          selected = winner(list, fallback, confirm);
        } else {
          TRACE.fine(() -> "E02 extra incomplete=" + extra.count + "; ignoring partial extension");
        }
      }
      var chosen = selected;
      TRACE.fine(() -> "E02 selected pairs=" + confirm.count + " " + report(list, confirm)
          + " chosen=" + chosen.plan + " ns=" + (clock.getAsLong() - traceStart));
      return chosen == fallback ? Optional.empty() : Optional.of(chosen.plan);
    }
  }

  private static Arm winner(List<Arm> finalists, Arm stay, Batch batch) {
    var best = stay;
    var original = batch.scores.get(stay);
    for (var candidate : finalists) {
      if (candidate == stay) continue;
      var other = batch.scores.get(candidate);
      if (!candidate.plan.contract().equals(stay.plan.contract())
          && (batch.backruns.get(candidate) > batch.backruns.get(stay)
              || batch.risks.get(candidate).needsConfirmationOver(batch.risks.get(stay)))) continue;
      if (PairedSettlementComparison.hasClearGain(original, other)
          && mean(other) > mean(batch.scores.get(best))) best = candidate;
    }
    return best;
  }

  private static double mean(List<Integer> scores) {
    return scores.stream().mapToInt(Integer::intValue).average().orElseThrow();
  }

  private static Optional<PreparationPlan> timeout(String stage, int pairs) {
    TRACE.fine(() -> "E02 timeout stage=" + stage + " completed=" + pairs + " fallback=legacy");
    return Optional.empty();
  }

  private static String report(List<Arm> arms, Batch batch) {
    return arms.stream().map(a -> a.plan.contract() + "/" + a.plan.friend()
        + "/" + a.plan.openingLead() + "/" + a.plan.secondLead()
        + " score=" + batch.scores.get(a) + " backrun=" + batch.backruns.get(a)).toList().toString();
  }

  private record Arm(PreparationPlan plan, PreparedRoundEvaluator.ResolvedPreparation resolved) {}
  private record Outcome(int chips, RoundResult result, boolean collapsed) {}
  private static final class Batch {
    final Map<Arm,List<Integer>> scores = new LinkedHashMap<>();
    final Map<Arm,Integer> backruns = new LinkedHashMap<>();
    final Map<Arm,MainSuitRisk> risks = new LinkedHashMap<>();
    final Map<Arm,List<Outcome>> results = new LinkedHashMap<>();
    int count;
    Batch(List<Arm> arms) {
      for (var a : arms) {
        scores.put(a,new ArrayList<>());
        backruns.put(a,0);
        risks.put(a,new MainSuitRisk());
        results.put(a,new ArrayList<>());
      }
    }
    void add(Arm a, Outcome r) {
      scores.get(a).add(r.chips());
      results.get(a).add(r);
      var end = r.result();
      if (end.teamPoints() <= end.contract().points() - 10) backruns.merge(a,1,Integer::sum);
      risks.get(a).record(r.collapsed(),end);
    }
    void append(Batch other) {
      other.results.forEach((a, rr) -> rr.forEach(r -> add(a,r)));
      count += other.count;
    }
  }

  private record Trial(List<Bid> history, List<Card> seen, List<PublicBid> auction, List<Card> unknown,
                       LongSupplier clock, long deadline, PreparationReplayMemo memo) {
    boolean expired() {
      if (Thread.currentThread().isInterrupted()) throw new CancellationException();
      return clock.getAsLong() >= deadline;
    }
    RoundState start(List<Card> pool) {
      var r = PreparedRoundEvaluator.createRound(seen.subList(0,10), history.get(0),
          seen.subList(10,13), pool, auction);
      for (int i=1; i<history.size(); i++) {
        var bid = history.get(i);
        if (!bid.equals(r.contract())) r.reviseContract(DECLARER,bid);
      }
      r.takeKitty(DECLARER);
      return r;
    }
    Batch pairs(List<Arm> arms,int n,RoundService service,Random rng,boolean full,
        List<List<Card>> loan,String seenKey) {
      var batch = new Batch(arms);
      boolean borrowed = !loan.isEmpty();
      for (int sample=0; sample<n; sample++) {
        var draw = borrowed ? loan.get(sample) : new ArrayList<>(unknown);
        if (!borrowed) Collections.shuffle(draw,rng);
        var paid = new LinkedHashMap<Arm,Outcome>();
        // Retain both the allocation and legacy's actual settlement RNG salt.
        try (var allocation = ChipEvaluation.withDraw(draw, borrowed ? seenKey : full)) {
          for (int k=0; k<arms.size(); k++) {
            if (expired()) return batch;
            var a = arms.get((k+sample)%arms.size());
            // Only the borrowed bank uses legacy's exact trial stopping policy.
            var trial = borrowed
                ? memo.trial(seen,history,auction,draw,a.resolved,service,
                    () -> play(draw,a,service,false))
                : play(draw,a,service,!full);
            if (trial == null || expired()) return batch;
            var result = trial.result();
            paid.put(a,new Outcome(trial.chips().immediate(),result,MainSuitRisk.collapsed(result,trial.history())));
          }
        }
        // Both settlement and risk are committed only after the whole paired draw.
        paid.forEach(batch::add);
        batch.count++;
      }
      return batch;
    }

    private PreparationReplayMemo.Replay play(List<Card> draw,Arm a,RoundService service,
        boolean earlySetting) {
      var r = start(draw);
      PreparedRoundEvaluator.applyPreparation(r,a.resolved);
      while (r.phase() != GamePhase.FINISHED) {
        if (expired()) return null;
        if (earlySetting && SettingProof.canDeclare(r.currentView())) r.declareSetting(r.currentView().self());
        else service.advance(r);
      }
      return expired() ? null : PreparationReplayMemo.Replay.of(r);
    }
  }
}