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

  private static DiscardLine line(String sides, String buried) {
    var kept = cards("HA HK HQ HJ H10 " + sides);
    var removed = cards(buried);
    assertEquals(10, kept.size());
    var seen = new java.util.HashSet<>(kept);
    seen.addAll(removed);
    assertEquals(13, seen.size());
    return DiscardLine.analyze(mighty.model.Suit.CLUB, Trump.HEART, kept, removed);
  }

  @Test
  void concentratingLowCardsAloneDoesNotImproveTheHand() {
    var shortLine = line("C4 C5 C6 D5 D6", "C7 S4 S5");
    var longLine = line("C4 C5 C6 C7 D6", "D5 S4 S5");
    assertEquals(shortLine.size() + 1, longLine.size());
    for (var holding : List.of(shortLine, longLine)) {
      assertEquals(0, holding.tops());
      assertFalse(holding.developable());
    }
  }

  @Test
  void preservesLengthWhenRemovingTheAcePromotesTheKing() {
    var longLine = line("C4 C5 C6 CK D6", "D5 S4 S5");
    var shortLine = line("C4 C5 CK D5 D6", "C6 S4 S5");
    for (var holding : List.of(longLine, shortLine)) {
      assertEquals(0, holding.tops());
      assertEquals(CardParser.parse("CA"), holding.outside().get(0));
      assertEquals(CardParser.parse("CK"), holding.high());
      assertEquals(1, holding.rounds());
      assertEquals(1, holding.promoted());
    }
    assertEquals(shortLine.size() + 1, longLine.size());
    assertEquals(1, line("C4 C5 C6 CK D6", "CA S4 S5").tops());
  }

  @Test
  void buriesAnExposedPointRatherThanCarryingItIntoALoss() {
    var buried = line("C4 C5 C6 D5 D6", "C10 S4 S5");
    var exposed = line("C4 C5 C10 D5 D6", "C6 S4 S5");
    assertEquals(0, buried.exposedPoints());
    assertEquals(1, exposed.exposedPoints());
    assertEquals(buried.size(), exposed.size());
    assertFalse(exposed.developable());
  }
}
