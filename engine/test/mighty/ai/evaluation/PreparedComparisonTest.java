package mighty.ai.evaluation;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Collections;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class PreparedComparisonTest {
  @Test
  void expandingAndShrinkingRetainsTheExactCompletedPrefix() {
    var evaluator = new PreparedRoundEvaluator();
    var bid = new mighty.game.bidding.Bid(16, mighty.model.Trump.SPADE);
    var seen = mighty.data.CardParser.parseList("S4 S7 S9 SQ DK DA H5 H6 H7 HJ C4 C6 JK");
    var plan = new mighty.ai.preparation.PreparationPlan(bid,
        mighty.data.CardParser.parseList("C4 C6 HJ"), mighty.game.friend.SpecialFriend.FIRST_TRICK,
        "FIRST_TRICK", java.util.Optional.of((mighty.model.StandardCard) mighty.data.CardParser.parse("H5")));
    var first = evaluator.preparedSamples(bid, seen, plan, java.util.List.of(), 1, true);
    var more = evaluator.preparedSamples(bid, seen, plan, java.util.List.of(), 3, true);
    var fewer = evaluator.preparedSamples(bid, seen, plan, java.util.List.of(), 2, true);
    assertEquals(3, more.size());
    assertEquals(2, fewer.size());
    assertSame(first.get(0), more.get(0));
    assertSame(more.get(1), fewer.get(1));
  }

  @Test
  void expandsVariablePairsEvenWhenMeanDifferenceExceedsFour() {
    var differences = IntStream.range(0, 32).map(i -> i % 2 == 0 ? 38 : -28).boxed().toList();
    assertTrue(PreparedRoundEvaluator.needsConfirmation(differences));
  }

  @Test
  void stableLargeAdvantageDoesNotNeedExpansion() {
    assertFalse(PreparedRoundEvaluator.needsConfirmation(Collections.nCopies(32, 6)));
  }

  @Test
  void closeAndUndersampledComparisonsRemainConservative() {
    assertTrue(PreparedRoundEvaluator.needsConfirmation(Collections.nCopies(32, 4)));
    assertTrue(PreparedRoundEvaluator.needsConfirmation(Collections.singletonList(12)));
  }
}
