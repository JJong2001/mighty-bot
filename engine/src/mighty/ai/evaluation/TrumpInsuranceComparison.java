package mighty.ai.evaluation;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.ai.analysis.HoldingControl;
import mighty.ai.preparation.PreparationPlan;
import mighty.game.bidding.Bid;
import mighty.game.round.RoundResult;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicTrick;
import mighty.model.*;

/** Evidence for giving up trump insurance when considering the next NT contract. */
final class TrumpInsuranceComparison {
  private TrumpInsuranceComparison() {}

  record Main(Suit suit, HoldingControl cards) {}

  record Evidence(Main main, int otherLoose) {
    boolean needsConfirmation(int points) {
      // A high opener is not evidence that the cards behind it run. An
      // established alternate main is permitted, but several short tops are not.
      int topRun = main.cards().topRun();
      boolean fragileMain = main.cards().length() < 4
          || topRun < 3
          || (main.cards().length() - topRun > (points >= 19 ? 0 : 1));
      return fragileMain || points >= 19 && otherLoose > 1;
    }
  }

  static boolean applies(Bid current, Bid next) {
    return current.trump() != Trump.NO_TRUMP && next.trump() == Trump.NO_TRUMP
        && current.points() >= 16 && next.points() < Bid.MAX_POINTS
        && next.points() == current.points() + 1;
  }

  static Evidence analyze(Bid current, List<Card> seen, PreparationPlan plan) {
    var kept = seen.stream().filter(c -> !plan.discarded().contains(c)).toList();
    var lines = Arrays.stream(Suit.values())
        .map(s -> new Main(s, HoldingControl.analyze(kept, plan.discarded(), Trump.NO_TRUMP, s)))
        .toList();
    var original = lines.stream().filter(l -> current.trump().matches(l.suit())).findFirst().orElseThrow();
    var otherRun = lines.stream().filter(l -> l != original && l.cards().topRun() >= 4
            && l.cards().topRun() == l.cards().length())
        .max(Comparator.comparingInt(l -> l.cards().topRun()));
    // The former trump is the reference. Only a fully standing alternate
    // run is evidence we would actually switch which suit carries the hand.
    var main = otherRun.filter(l -> l.cards().topRun() > original.cards().topRun()).orElse(original);
    int otherLoose = lines.stream().filter(l -> l != main)
        .mapToInt(l -> l.cards().length() - l.cards().topRun()).sum();
    return new Evidence(main, otherLoose);
  }

  static Optional<Main> mainForConfirmation(Bid current, List<Card> seen, PreparationPlan plan) {
    return applies(current, plan.contract()) ? Optional.of(analyze(current, seen, plan).main())
        : Optional.empty();
  }

  record Outcome(boolean mainInterrupted, boolean plannedYield, boolean recoveredMain,
      boolean sustainedMainLoss, boolean backrun, boolean friendEnabledDiscard, int lostSidePoints) {
    boolean severe() {
      return sustainedMainLoss || backrun;
    }
  }

  static Outcome audit(RoundResult result, List<PublicTrick> history, Suit main,
      PreparationPlan preparation, List<Card> kept) {
    boolean interrupted = false, plannedYield = false, recoveredMain = false;
    boolean sustained = false, waitingToCash = false, friendEnabledDiscard = false;
    int lostSidePoints = 0, enemyRun = 0, enemyRunPoints = 0;
    int remainingMain = (int) kept.stream().filter(c -> c instanceof StandardCard s
        && s.suit() == main && !s.equals(Rules.mighty(result.contract().trump()))).count();
    var trump = result.contract().trump();
    for (var trick : history) {
      var first = trick.cards().get(0);
      var leadSuit = Rules.conditionsFor(trump, trick.number(), first.action()).leadSuit();
      var winner = trick.winner();
      boolean wonByFriend = result.friend().filter(winner::equals).isPresent();
      boolean wonByDeclarer = result.declarer().equals(winner);
      boolean ownMainLead = leadSuit == main && trick.leader().equals(result.declarer());
      if (trick.cards().stream().filter(p -> p.seat().equals(result.declarer()))
          .map(p -> p.action().card()).anyMatch(c -> c instanceof StandardCard s
              && s.suit() == main && !s.equals(Rules.mighty(trump)))) remainingMain--;
      if (wonByFriend || wonByDeclarer) {
        if (enemyRun > 0) waitingToCash = true;
        enemyRun = 0;
        enemyRunPoints = 0;
        if (waitingToCash && wonByDeclarer && ownMainLead) {
          recoveredMain = true;
          waitingToCash = false;
        }
      } else {
        if (ownMainLead && remainingMain > 0) {
          interrupted = true;
          plannedYield |= first.action() instanceof mighty.game.action.StandardPlay sp
              && !sp.call() && sp.card().points() == 0
              && (trick.number().isFirst() && preparation.openingLead().filter(sp.card()::equals).isPresent()
                  || trick.number().value() == 2 && preparation.secondLead().filter(sp.card()::equals).isPresent());
          enemyRun = Math.max(1, enemyRun);
        } else if (enemyRun > 0) {
          enemyRun++;
        }
        if (enemyRun > 0) {
          enemyRunPoints += trick.points();
          // Even a deliberate entry can fail, but a single loss is not a collapse.
          sustained |= !result.succeeded() && (enemyRun >= 3 || enemyRun >= 2 && enemyRunPoints >= 4);
        }
        if (leadSuit != main) lostSidePoints += trick.points();
      }
      // Observe the actual win and off-suit ordinary discard. This marks a
      // real help opportunity, not proof that the discarded card would've lost.
      if (wonByFriend && trick.leader().equals(winner)
          && first.action().card() instanceof StandardCard lead
          && !lead.equals(Rules.mighty(trump))) {
        friendEnabledDiscard |= trick.cards().stream()
            .filter(p -> p.seat().equals(result.declarer()))
            .map(p -> p.action().card()).anyMatch(c -> c instanceof StandardCard s
                && s.suit() != leadSuit && !s.equals(Rules.mighty(trump)));
      }
    }
    return new Outcome(interrupted, plannedYield, recoveredMain, sustained,
        result.teamPoints() <= result.contract().points() - 10, friendEnabledDiscard, lostSidePoints);
  }

  // Only on already-randomized hypothetical deals, never on live opponent holdings.
  record OutsideShape(boolean concentrated, boolean topWithFriend) {}

  static OutsideShape sampleOutside(List<Card> pool, RoundResult result, Main main) {
    int largestEnemy = 0;
    int topRank = 0;
    int topSeat = -1;
    int friendSeat = result.friend().map(seat -> seat.index()).orElse(-1);
    for (int i = 0; i < 4; i++) {
      int count = 0;
      for (var c : pool.subList(i * 10, (i + 1) * 10)) {
        if (!(c instanceof StandardCard card) || card.suit() != main.suit()
            || card.equals(Rules.mighty(Trump.NO_TRUMP))) continue;
        count++;
        if (card.rank().value() > topRank) {
          topRank = card.rank().value();
          topSeat = i + 1;
        }
      }
      if (i + 1 != friendSeat) largestEnemy = Math.max(largestEnemy, count);
    }
    return new OutsideShape(main.cards().length() > 0 && largestEnemy >= main.cards().length(),
        friendSeat > 0 && topSeat == friendSeat);
  }
}