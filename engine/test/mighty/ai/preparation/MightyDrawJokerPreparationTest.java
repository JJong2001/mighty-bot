package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.ai.planning.MightyDrawJokerPlan;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.model.Joker;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class MightyDrawJokerPreparationTest {
  private static final Bid NT = MightyDrawJokerPlan.CONTRACT;
  private static final String HAND = "SK SQ SJ S10 DA DK DQ DJ D8 C3 H2 H3 C2";
  private static final String ROUTE = "MIGHTY_DRAW_JOKER";

  @Test void keepsTheNewRouteAsAnExplicitSameContractCandidate() {
    var view = new DiscardView(new Seat(0), NT, CardParser.parseList(HAND));
    var key = mighty.ai.PersonalStrategyDefaults.F02;
    var old = System.getProperty(key);
    try {
      System.setProperty(key, "true");
      // Leading SK to draw an unaccounted Mighty intentionally exposes the first lead.
      assertNoRoute(NT, HAND);
      System.setProperty(key, "false");
      assertLegacyCandidate(view);
    } finally {
      if (old == null) System.clearProperty(key); else System.setProperty(key, old);
    }
  }

  private static void assertLegacyCandidate(DiscardView view) {
    var plans = new DiscardPlanExplorer().explore(view, NT);
    var route = plans.stream().map(DiscardPlanExplorer.Candidate::plan)
        .filter(p -> p.reason().equals(ROUTE)).findFirst().orElseThrow();
    assertEquals(NT, route.contract());
    assertEquals(new CardFriend(Joker.INSTANCE), route.friend());
    assertEquals(CardParser.parse("SK"), route.openingLead().orElseThrow());
    assertTrue(plans.stream().anyMatch(c -> c.plan().contract().equals(NT)
        && !c.plan().friend().equals(new CardFriend(Joker.INSTANCE))));
  }

  @Test void noRouteWhenGunIsUnseenSpadesAreBrokenOrContractIsHigher() {
    assertNoRoute(NT, HAND.replace("C3", "C4"));
    assertNoRoute(NT, HAND.replace("SQ", "S2"));
    assertNoRoute(NT, HAND.replace("C3", "JK"));
    assertNoRoute(new Bid(16, Trump.NO_TRUMP), HAND);
  }

  @Test void cannotPlanAFirstLeadThatWasBuried() {
    assertTrue(MightyDrawJokerPlan.opening(
        CardParser.parseList("SQ SJ S10 S9 DA DK DQ D8 C3 C7"),
        CardParser.parseList("SK H2 H3")).isEmpty());
  }

  private static void assertNoRoute(Bid bid, String hand) {
    var view = new DiscardView(new Seat(0), bid, CardParser.parseList(hand));
    assertFalse(new DiscardPlanExplorer().explore(view, bid).stream()
        .anyMatch(c -> c.plan().reason().equals(ROUTE)));
  }
}