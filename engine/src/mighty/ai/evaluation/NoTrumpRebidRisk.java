package mighty.ai.evaluation;

import java.util.Comparator;
import java.util.List;
import mighty.ai.preparation.PreparationPlan;
import mighty.ai.planning.NamedKingEntryPlan;
import mighty.ai.analysis.HoldingControl;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.game.rule.Rules;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** A visible-card risk marker, not a prohibition on a legal no-trump transition. */
public final class NoTrumpRebidRisk {
  public static final String ORDINARY_RAISE_OPTION = "mighty.experimental.noTrumpOrdinaryRaiseProof";

  private NoTrumpRebidRisk() {}

  /**
   * A small same-multiplier raise gives little upside but may turn a made
   * contract into a set. Price this on fresh matched actual settlements, not
   * a second hand-score penalty. Waive the added proof only for a fully
   * controlled holding: both specials and no ordinary cards needing help.
   * This marker does not apply to full or to a change of denomination.
   */
  public static boolean requiresOrdinaryRaiseConfirmation(Bid current, List<Card> seen,
      PreparationPlan plan) {
    var next = plan.contract();
    if (!Boolean.getBoolean(ORDINARY_RAISE_OPTION) || current.trump() != Trump.NO_TRUMP
        || next.trump() != Trump.NO_TRUMP || next.points() <= current.points()
        || next.points() == Bid.MAX_POINTS) return false;
    var kept = seen.stream().filter(c -> !plan.discarded().contains(c)).toList();
    if (!kept.contains(Rules.mighty(Trump.NO_TRUMP)) || !kept.contains(Joker.INSTANCE))
      return true;
    for (var suit : Suit.values()) {
      var line = HoldingControl.analyze(kept, plan.discarded(), Trump.NO_TRUMP, suit);
      if (line.topRun() < line.length()) return true;
    }
    return false;
  }

  public static boolean requiresMidrangeConfirmation(Bid current, List<Card> seen,
      PreparationPlan plan) {
    return requiresDoubleBlockerConfirmation(current, seen, plan)
        || requiresOrdinaryRaiseConfirmation(current, seen, plan);
  }

  public static boolean requiresPreparedConfirmation(Bid current, List<Card> seen, PreparationPlan plan) {
    boolean fragileRaise = current.points() == 15 && current.trump() != Trump.NO_TRUMP
        && plan.contract().trump() == current.trump() && plan.contract().points() > current.points()
        && riskySameSuitFull(current, seen, plan, true);
    return fragileRaise || requiresMidrangeConfirmation(current,seen,plan) || requiresFastFallback(current, seen, plan)
        || plan.requestsNoTrumpSupportTrial()
        || namedReturnNeedsConfirmation(current, seen, plan)
        || TrumpInsuranceComparison.applies(current, plan.contract())
            && TrumpInsuranceComparison.analyze(current, seen, plan)
                .needsConfirmation(plan.contract().points());
  }

  /**
   * A substantial suit that needs two outside ordinary honors removed, or
   * two distinct development suits with such gaps, is a distribution risk.
   * Count the gaps above the first unresolved retained rank after natural
   * tops, not a speculative count of Mighty/Joker sweeps. This marker is
   * independent of special ownership and does not prohibit an NT candidate.
   */
  public static boolean doubleBlockerExposure(List<Card> seen,PreparationPlan plan) {
    if(plan.contract().trump()!=Trump.NO_TRUMP) return false;
    var mighty=Rules.mighty(Trump.NO_TRUMP);
    var kept=seen.stream().filter(card->!plan.discarded().contains(card)).toList();
    int longest=0;
    for(var suit:Suit.values()) longest=Math.max(longest,HoldingControl.analyze(kept,plan.discarded(),Trump.NO_TRUMP,suit).length());
    int connectedRiskSuits=0;
    boolean materialLongRisk=false;
    for(var suit:Suit.values()) {
      var held=kept.stream().filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
          .filter(c->c.suit()==suit&&!c.equals(mighty))
          .sorted(Comparator.comparingInt((StandardCard c)->c.rank().value()).reversed()).toList();
      if(held.size()<3) continue;
      var line=HoldingControl.analyze(kept,plan.discarded(),Trump.NO_TRUMP,suit);
      if(line.topRun()>=2||line.topRun()>=held.size()) continue;
      int next=held.get(line.topRun()).rank().value();
      long blockers=DeckFactory.create().stream().filter(StandardCard.class::isInstance)
          .map(StandardCard.class::cast).filter(c->c.suit()==suit&&!c.equals(mighty)
              && !seen.contains(c)&&c.rank().value()>next).count();
      if(blockers>=2){
        connectedRiskSuits++;
        if(held.size()>=4&&held.size()==longest) materialLongRisk=true;
      }
    }
    return materialLongRisk||connectedRiskSuits>=2;
  }

  public static boolean requiresDoubleBlockerConfirmation(Bid current,List<Card> seen,PreparationPlan plan) {
    return plan.contract().points()>current.points()&&doubleBlockerExposure(seen,plan);
  }

  private static boolean namedReturnNeedsConfirmation(Bid current, List<Card> seen, PreparationPlan plan) {
    var next = plan.contract();
    if (next.points() <= current.points() || !plan.reason().equals(NamedKingEntryPlan.ROUTE)) return false;
    if (next.points() == Bid.MAX_POINTS) return true;
    if (next.trump() == Trump.NO_TRUMP) return false;
    var kept = seen.stream().filter(c -> !plan.discarded().contains(c)).toList();
    var line = HoldingControl.analyze(kept, plan.discarded(), next.trump(), Suit.valueOf(next.trump().name()));
    return line.length() == 4 || line.topRun() == 0;
  }

  /** Outer auction samples play the drawn deal; do not prune the added recheck inside every sample. */
  public static boolean requiresFastFallback(Bid current, List<Card> seen, PreparationPlan plan) {
    return requiresConfirmation(current, seen, plan) || riskySameSuitFull(current, seen, plan);
  }

  private static boolean riskySameSuitFull(Bid current, List<Card> seen, PreparationPlan plan) {
    return riskySameSuitFull(current, seen, plan, false);
  }

  private static boolean riskySameSuitFull(Bid current, List<Card> seen, PreparationPlan plan,
      boolean includePartial) {
    var proposed = plan.contract();
    var trump = proposed.trump();
    if (trump == Trump.NO_TRUMP || current.trump() != trump || current.points() >= Bid.MAX_POINTS
        || !includePartial && proposed.points() != Bid.MAX_POINTS) return false;
    var mighty = Rules.mighty(trump);
    var kept = seen.stream().filter(card -> !plan.discarded().contains(card)).toList();
    if (kept.contains(mighty) && kept.contains(Joker.INSTANCE)) return false;
    var held = kept.stream().filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
        .filter(card -> trump.matches(card.suit()) && !card.equals(mighty))
        .sorted(Comparator.comparingInt((StandardCard card) -> card.rank().value()).reversed())
        .toList();
    if (held.size() < 3) return false;
    var outside = DeckFactory.create().stream().filter(StandardCard.class::isInstance)
        .map(StandardCard.class::cast)
        .filter(card -> trump.matches(card.suit()) && !card.equals(mighty) && !seen.contains(card))
        .toList();
    int topRun = 0;
    for (var card : held) {
      if (outside.stream().anyMatch(other -> other.rank().value() > card.rank().value())) break;
      topRun++;
    }
    if (topRun > 1) return false;
    int nextRank = held.get(topRun).rank().value();
    return outside.stream().filter(card -> card.points() > 0 && card.rank().value() > nextRank).count() >= 3;
  }


  public static boolean requiresConfirmation(Bid current, List<Card> seen, PreparationPlan plan) {
    if (current.trump() == Trump.NO_TRUMP || plan.contract().trump() != Trump.NO_TRUMP
        || plan.contract().points() <= current.points()) return false;
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    var kept = seen.stream().filter(card -> !plan.discarded().contains(card)).toList();
    if (kept.contains(mighty) == kept.contains(Joker.INSTANCE)) return false;

    boolean disconnectedLongSuit = false;
    int developmentSuitsWithTwoBlockers = 0;
    // An established run is not the same as several honors that work only after
    // asking a partner for another lead. Count both using only the known 13 cards.
    for (var suit : Suit.values()) {
      var held = kept.stream().filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
          .filter(card -> card.suit() == suit && !card.equals(mighty))
          .sorted(Comparator.comparingInt((StandardCard card) -> card.rank().value()).reversed())
          .toList();
      if (held.size() < 3) continue;
      var outside = DeckFactory.create().stream().filter(StandardCard.class::isInstance)
          .map(StandardCard.class::cast)
          .filter(card -> card.suit() == suit && !card.equals(mighty) && !seen.contains(card))
          .toList();
      int topRun = 0;
      for (var card : held) {
        if (outside.stream().anyMatch(other -> other.rank().value() > card.rank().value())) break;
        topRun++;
      }
      if (held.size() >= 4 && topRun >= 3) return false;
      if (topRun <= 1) {
        int nextRank = held.get(topRun).rank().value();
        long blockers = outside.stream()
            .filter(card -> card.points() > 0 && card.rank().value() > nextRank).count();
        disconnectedLongSuit |= held.size() >= 4 && blockers >= 3;
        if (blockers >= 2) developmentSuitsWithTwoBlockers++;
      }
    }
    // With only one of Mighty/Joker, two suits that each need multiple missing
    // honors cleared are not independent cashing routes. A short ace is an
    // entry, but does not establish either of these suits.
    return disconnectedLongSuit || developmentSuitsWithTwoBlockers >= 2;
  }
}
