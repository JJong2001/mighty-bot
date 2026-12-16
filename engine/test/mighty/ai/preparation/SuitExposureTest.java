package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.data.CardParser;
import mighty.game.friend.CardFriend;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class SuitExposureTest {

  @Test
  void excludesCalledAceAndCountsLongHandsOnlyOnce() {
    var line = DiscardLine.analyze(Suit.SPADE, Trump.SPADE,
        CardParser.parseList("S10 S9 S8 S5 S3"), List.of());
    var target = new CardFriend(CardParser.parse("SA"));
    var two = SuitExposure.after(line, target, 2);
    var three = SuitExposure.after(line, target, 3);
    assertEquals(CardParser.parseList("SK SQ SJ"), three.threats());
    assertTrue(two.possibleSurvival() > three.possibleSurvival());
    assertTrue(three.noReturn() > 0);
    assertEquals(0, SuitExposure.after(line, target, 7).possibleSurvival());
    // 순환 전 상위 세 장 모두가 프렌드에게 있을 때만 야당 위협이 없다.
    assertEquals(1 - 9.0 * 8 * 7 / (39 * 38 * 37),
        SuitExposure.after(line, target, 0).possibleSurvival(), 1e-12);
  }

  @Test
  void aceDoesNotCoverTheGapAboveNine() {
    var line = DiscardLine.analyze(Suit.DIAMOND, Trump.DIAMOND,
        CardParser.parseList("DA D9 D7 D5 D3"), List.of());
    var afterAce = SuitExposure.after(line, new CardFriend(CardParser.parse("SA")), 1);
    assertEquals(CardParser.parseList("DK DQ DJ D10"), afterAce.threats());
    assertTrue(afterAce.possibleSurvival() > 0);
  }
}
