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
  private NoTrumpRebidRisk() {}

  public static boolean requiresPreparedConfirmation(Bid current, List<Card> seen, PreparationPlan plan) {
    return requiresFastFallback(current, seen, plan)
        || exposedLongTrumpRaise(current, seen, plan)
        || exposedSideRun(current, seen, plan)
        || plan.requestsNoTrumpSupportTrial()
        || namedReturnNeedsConfirmation(current, seen, plan)
        || TrumpInsuranceComparison.applies(current, plan.contract())
            && TrumpInsuranceComparison.analyze(current, seen, plan)
                .needsConfirmation(plan.contract().points());
  }

  // 기루를 끝까지 뽑는 데 사용한 특수 카드를 사이드 회수에도 쓴 것으로 보지 않는다.
  static boolean exposedLongTrumpRaise(Bid current, List<Card> seen, PreparationPlan plan) {
    var next = plan.contract();
    var trump = current.trump();
    if (trump == Trump.NO_TRUMP || (next.trump() != trump && next.trump() != Trump.NO_TRUMP)
        || next.points() <= current.points())
      return false;
    trump = next.trump();
    var kept = seen.stream().filter(c -> !plan.discarded().contains(c)).toList();
    var primary = Suit.valueOf(current.trump().name());
    var main = HoldingControl.analyze(kept, plan.discarded(), trump, primary);
    if (main.length() <= kept.size() / 2 || main.topRun() == main.length()) return false;
    int exposed = 0;
    for (var suit : Suit.values()) {
      if (suit == primary) continue;
      var side = HoldingControl.analyze(kept, plan.discarded(), trump, suit);
      if (side.topRun() > 0) return false;
      exposed += side.length();
    }
    return exposed > 0 && exposed >= Bid.MAX_POINTS - next.points();
  }

  private static boolean exposedSideRun(Bid current, List<Card> seen, PreparationPlan plan) {
    var trump = plan.contract().trump();
    if (current.trump() == Trump.NO_TRUMP || (current.trump() != trump && trump != Trump.NO_TRUMP)
        || plan.contract().points() <= current.points()
        || Bid.MAX_POINTS - plan.contract().points() >= 4) return false;
    var kept = seen.stream().filter(c -> !plan.discarded().contains(c)).toList();
    if (kept.contains(Rules.mighty(trump))) return false;
    // 외부 탑에 점수 연결을 내줘야 하면 한 구에 주공 점수와 야당 세 점이 실릴 수 있다.
    for (var suit : Suit.values()) {
      if (trump.matches(suit)) continue;
      var line = HoldingControl.analyze(kept, plan.discarded(), trump, suit);
      if (plan.friend() instanceof mighty.game.friend.CardFriend friend
          && friend.card() instanceof StandardCard named && named.suit() == suit
          && named.rank() == mighty.model.Rank.ACE) continue;
      if (line.blockers() == 1 && line.connected() >= 3
          && kept.stream().anyMatch(c -> c instanceof StandardCard card
              && card.suit() == suit && c.points() > 0)) return true;
    }
    return false;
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
    var proposed = plan.contract();
    var trump = proposed.trump();
    if (trump == Trump.NO_TRUMP || current.trump() != trump || current.points() >= Bid.MAX_POINTS
        || proposed.points() != Bid.MAX_POINTS) return false;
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
