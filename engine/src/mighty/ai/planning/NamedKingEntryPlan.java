package mighty.ai.planning;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import mighty.game.rule.Rules;
import mighty.model.*;

/** Low side lead to the external king, retaining the ace and a distinct long main. */
public record NamedKingEntryPlan(StandardCard friend, StandardCard opening) {
  public static final String ROUTE = "NAMED_KING_ENTRY";

  public static Stream<NamedKingEntryPlan> candidates(
      List<Card> kept, List<Card> buried, Trump trump, Suit main) {
    var mighty = Rules.mighty(trump);
    if (!kept.contains(mighty) || !kept.contains(Joker.INSTANCE)) return Stream.empty();
    return Arrays.stream(Suit.values()).filter(suit -> suit != main && !trump.matches(suit))
        .flatMap(suit -> {
          var ace = new StandardCard(suit, Rank.ACE);
          var king = new StandardCard(suit, Rank.KING);
          // The ace must be an ordinary later winner, not the Mighty's one reserved control.
          if (ace.equals(mighty) || !kept.contains(ace) || kept.contains(king) || buried.contains(king))
            return Stream.empty();
          return kept.stream().filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
              .filter(c -> c.suit() == suit && c.points() == 0 && !c.equals(Rules.gun(trump)))
              .min(Comparator.comparingInt(c -> c.rank().value()))
              .stream().map(opening -> new NamedKingEntryPlan(king, opening));
        });
  }
}