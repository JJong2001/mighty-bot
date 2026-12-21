package mighty.ai.evaluation;

import static org.junit.jupiter.api.Assertions.*;

import mighty.ai.preparation.PreparationPlan;
import mighty.data.CardParser;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class LongTrumpRiskTest {
  @Test
  void independentSideWinnerChangesOnlyTheLongTrumpRisk() {
    var current = new Bid(16, Trump.DIAMOND);
    var raise = new PreparationPlan(new Bid(18, Trump.DIAMOND), CardParser.parseList("H2 H10 HQ"),
        new CardFriend(CardParser.parse("SA")), "TEST");
    var seen = "S2 D2 D4 DK DA H2 H5 H10 HQ JK D5 D7 D10";
    assertTrue(NoTrumpRebidRisk.exposedLongTrumpRaise(current, CardParser.parseList(seen), raise));
    assertFalse(NoTrumpRebidRisk.exposedLongTrumpRaise(current,
        CardParser.parseList(seen.replace("H5", "HA")), raise));
    assertFalse(NoTrumpRebidRisk.exposedLongTrumpRaise(raise.contract(), CardParser.parseList(seen), raise));
  }
}
