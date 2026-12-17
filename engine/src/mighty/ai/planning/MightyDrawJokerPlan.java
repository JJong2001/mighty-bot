package mighty.ai.planning;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import mighty.game.bidding.Bid;
import mighty.game.rule.Rules;
import mighty.model.*;

/** A narrow 15NT alternative: force the Mighty out with spades, then regain the lead via Joker. */
public final class MightyDrawJokerPlan {
  public static final Bid CONTRACT = new Bid(15, Trump.NO_TRUMP);

  private MightyDrawJokerPlan() {}

  public static Optional<StandardCard> opening(List<Card> kept, List<Card> buried) {
    var gun = Rules.gun(Trump.NO_TRUMP);
    var king = new StandardCard(Suit.SPADE, Rank.KING);
    if (!kept.contains(king) || kept.contains(Rules.mighty(Trump.NO_TRUMP)) || kept.contains(Joker.INSTANCE)
        || !(kept.contains(gun) || buried.contains(gun))) return Optional.empty();
    int spades = topRun(kept, buried, Suit.SPADE, 13);
    if (spades < 3) return Optional.empty();
    for (var suit : Suit.values()) {
      if (suit == Suit.SPADE) continue;
      int tops = topRun(kept, buried, suit, 14);
      long length = kept.stream().filter(c -> c instanceof StandardCard s && s.suit() == suit).count();
      if (tops >= 3 && length >= 4 && tops + spades >= 7)
        return Optional.of(king);
    }
    return Optional.empty();
  }

  private static int topRun(List<Card> kept, List<Card> buried, Suit suit, int high) {
    var owns = ranks(kept, suit);
    var removed = ranks(buried, suit);
    int count = 0;
    for (int rank = high; rank >= 2; rank--) {
      if (owns.contains(rank)) count++;
      else if (!removed.contains(rank)) break;
    }
    return count;
  }

  private static java.util.Set<Integer> ranks(List<Card> cards, Suit suit) {
    return cards.stream().filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
        .filter(c -> c.suit() == suit).map(c -> c.rank().value()).collect(Collectors.toSet());
  }
}