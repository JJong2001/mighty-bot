package mighty.ai.preparation;

import java.util.List;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.friend.FriendSelection;
import mighty.game.friend.SpecialFriend;
import mighty.game.rule.Rules;
import mighty.model.*;

/**
 * Candidate admission for weak no-trump promotion, not a settlement penalty.
 * A special-card entry/round is a finite resource; two independent broken
 * suits do not both inherit it. Count ordinary unresolved honors before
 * crediting any continuation, and let paired play price distribution and
 * ordinary side/trump recovery instead of assuming those winners.
 */
final class WeakNoTrumpRecoveryAlternatives {
  static final String OPTION = "mighty.experimental.weakNoTrumpRecoveryAlternatives";

  private WeakNoTrumpRecoveryAlternatives() {}

  record Exposure(int maxLongGaps, int totalDevelopmentGaps, int independentTops,
                  boolean hasOwnSpecial) {
    boolean needsInsuranceComparison() {
      // Even granting both specials a single independent removal round, a
      // seat can withhold high cards. A strong independent established run
      // is not the target of this particular comparison.
      return hasOwnSpecial && independentTops < 3
          && (maxLongGaps > 2 || totalDevelopmentGaps > 2);
    }
  }

  static Exposure exposure(List<Card> kept, List<Card> buried) {
    int longGaps = 0, totalGaps = 0, independent = 0;
    for (var suit : Suit.values()) {
      var line = DiscardLine.analyze(suit, Trump.NO_TRUMP, kept, buried);
      if (line.size() >= 4) independent = Math.max(independent, line.tops());
      if (line.size() < 4 || line.tops() >= line.size()) continue;
      var firstUnresolved = line.held().get(line.tops());
      int gaps = (int)line.outside().stream()
          .filter(c -> c.rank().value() > firstUnresolved.rank().value()).count();
      if (line.size() >= 5) longGaps = Math.max(longGaps, gaps);
      totalGaps += gaps;
    }
    return new Exposure(longGaps, totalGaps, independent,
        kept.contains(Joker.INSTANCE) || kept.contains(Rules.mighty(Trump.NO_TRUMP)));
  }

  static boolean admits(Bid current, Bid candidate, Bid floor, List<Card> kept, List<Card> buried,
      List<DiscardLine> suitedLines, DiscardLine main, DiscardPlanExplorer.Route route,
      Suit side, FriendSelection friend, StandardCard first, StandardCard second) {
    if (!Boolean.getBoolean(OPTION) || current.trump() != Trump.NO_TRUMP
        || current.points() < 16 || candidate.trump() == Trump.NO_TRUMP
        || !candidate.equals(floor) || candidate.points() >= Bid.MAX_POINTS
        || main.size() < 4 || !main.hasWater() || main.blockers() == 0
        || suitedLines.stream().noneMatch(l -> l != main && l.size() == 0)
        || !exposure(kept, buried).needsInsuranceComparison()) return false;

    boolean hasMighty = kept.contains(Rules.mighty(candidate.trump()));
    boolean hasJoker = kept.contains(Joker.INSTANCE);
    // The suited route must have a plausible first entry or return, not
    // necessarily guaranteed control. Keep bounded, executable route types.
    if (route == DiscardPlanExplorer.Route.SPECIAL && side == null
        && friend instanceof CardFriend target
        && (hasJoker && target.card().equals(Rules.mighty(candidate.trump()))
            || hasMighty && target.card() == Joker.INSTANCE)) {
      return main.low().equals(second) || main.low().equals(first);
    }
    if (hasMighty && hasJoker && friend == SpecialFriend.FIRST_TRICK
        && route == DiscardPlanExplorer.Route.FIRST_TRICK
        && side != null && first.suit() == side && first.points() == 0) return true;
    return false;
  }
}
