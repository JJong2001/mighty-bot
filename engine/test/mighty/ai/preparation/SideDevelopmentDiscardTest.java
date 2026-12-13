package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import mighty.data.CardParser;
import mighty.model.Card;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class SideDevelopmentDiscardTest {
  private static List<Card> cards(String codes) {
    return Arrays.stream(codes.split(" ")).map(CardParser::parse).toList();
  }

  private static double score(String sides, String buried) {
    return new RetainedHandEvaluator().score(
        cards("HA HK HQ HJ H10 " + sides), cards(buried), Trump.HEART);
  }

  @Test
  void concentratingLowCardsAloneDoesNotImproveTheHand() {
    assertEquals(score("C4 C5 C6 D5 D6", "C7 S4 S5"),
        score("C4 C5 C6 C7 D6", "D5 S4 S5"));
  }

  @Test
  void preservesLengthWhenRemovingTheAcePromotesTheKing() {
    assertTrue(score("C4 C5 C6 CK D6", "D5 S4 S5")
        > score("C4 C5 CK D5 D6", "C6 S4 S5"));
  }

  @Test
  void buriesAnExposedPointRatherThanCarryingItIntoALoss() {
    assertTrue(score("C4 C5 C6 D5 D6", "C10 S4 S5")
        > score("C4 C5 C10 D5 D6", "C6 S4 S5"));
  }
}
