package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.ai.planning.SuitFriendPlan;
import mighty.data.CardParser;
import mighty.game.friend.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class SidePromotionOpeningTest {
  private static final String HAND = "H4 D2 DQ DA S6 S10 SJ SQ SA JK";

  @Test
  void bothFriendRoutesLeadTheDiamondUnderTheQueen() {
    for (var friend : List.<FriendSelection>of(SpecialFriend.FIRST_TRICK, new CardFriend(card("DK")))) {
      var v = view(0, 0, Trump.SPADE, 17, HAND, "C4 CJ H10", friend,
          UnrevealedFriend.INSTANCE, List.of(), List.of());
      var result = new RulePlayPolicy().recommend(v);
      assertEquals(card("D2"), result.action().card(), result::reason);
    }
  }

  @Test
  void seesTheQueenBelowAnOrdinaryAceAsWell() {
    var kept = CardParser.parseList("SA JK H5 H6 H8 HA D2 DA DQ C4");
    var plan = SuitFriendPlan.promotions(kept, kept, Trump.HEART).get(0);
    assertEquals(card("D2"), plan.opening());
    assertEquals(card("DK"), plan.blocker());
    assertEquals(1, plan.promotedPoints());
  }

  @Test
  void buriedKingAndTwoOutsideHonorsAreNotPromotionRequests() {
    var kept = CardParser.parseList(HAND);
    var seen = CardParser.parseList(HAND + " DK C4 H10");
    assertTrue(SuitFriendPlan.promotions(kept, seen, Trump.SPADE).isEmpty());
    var blocked = CardParser.parseList(HAND.replace("DQ", "DJ"));
    assertTrue(SuitFriendPlan.promotions(blocked, blocked, Trump.SPADE).isEmpty());
  }
}
