package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.ai.planning.MightyDrawPlan;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MightyDrawPlanTest {

  private static final Bid BID = new Bid(17, Trump.NO_TRUMP);
  private static final List<Card> BURIED = CardParser.parseList("C4 C5 C6");

  @Test
  void comparesTheRouteWithoutAssumingMightyIsHeldByTheFriend() {
    var kept = CardParser.parseList("SK SQ SJ S10 S9 DA D2 HA HK CA");
    var path = MightyDrawPlan.find(kept, BURIED).orElseThrow();
    assertEquals(List.of(CardParser.parse("D2")), path.signals());
    assertEquals(0.9630109661069414, path.controlProbability(), 1e-12);
    assertFalse(path.allows(new Bid(20, Trump.NO_TRUMP)));
    assertFalse(path.allows(new Bid(17, Trump.DIAMOND)));
    var all = new ArrayList<>(kept);
    all.addAll(BURIED);
    var plans = new DiscardPlanExplorer().explore(new DiscardView(new Seat(0), BID, all), BID);
    assertTrue(
        plans.stream().anyMatch(c -> c.purpose().route() == DiscardPlanExplorer.Route.DRAW_MIGHTY
            && c.plan().friend().equals(new CardFriend(Joker.INSTANCE))
            && c.plan().contract().equals(BID)
            && c.plan().openingLead().orElseThrow().equals(CardParser.parse("SK"))));
  }

  @Test
  void lastTopCannotBeSpentToDrawMighty() {
    var buried = CardParser.parseList("S2 S3 S4");
    var kept = CardParser.parseList("SK SQ DA DK DQ D2 HA HK CA CK");
    assertTrue(MightyDrawPlan.find(kept, buried).isEmpty());
  }

  @Test
  void longOutsideHoldingCanProtectTheMissingRank() {
    var kept = CardParser.parseList("SK SQ SJ S10 S8 DA D2 HA HK CA");
    var path = MightyDrawPlan.find(kept, BURIED).orElseThrow();
    // 외부 삽 7장 중 9가 다섯 장 이상 가진 자리에 있으면 8을 이긴다.
    assertEquals(0.7980483243641139, path.controlProbability(), 1e-12);
    var buried = CardParser.parseList("S9 C5 C6");
    assertTrue(MightyDrawPlan.find(kept, buried).orElseThrow().controlProbability()
        > path.controlProbability());
  }

  @Test
  void oneExtraLoserNeedsHelp() {
    var plan = MightyDrawPlan.find(CardParser.parseList("SK SQ SJ S10 DA D2 HA HK CA C7"), BURIED)
        .orElseThrow();
    assertEquals(2, plan.loose());
    assertEquals(2, plan.signals().size());
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "SA SK SQ SJ S10 DA D2 HA HK CA",
      "JK SK SQ SJ S10 DA D2 HA HK CA",
      "SK SJ S10 S9 S8 DA D2 HA HK CA",
      "SK SQ SJ DA DK D2 HA HK CA CK",
      "SK SQ SJ S10 S9 DA DK DQ DJ D2",
      "SK SQ SJ S10 S9 DA HA C7 C8 C9",
      "SK SQ SJ S10 S9 DA HA HK C7 C8"
  })
  void rejectsMissingPrerequisites(String hand) {
    assertTrue(MightyDrawPlan.find(CardParser.parseList(hand), BURIED).isEmpty());
  }
}
