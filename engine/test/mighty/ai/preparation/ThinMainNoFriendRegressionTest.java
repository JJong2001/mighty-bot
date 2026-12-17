package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.DiscardView;
import mighty.game.observation.FriendView;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class ThinMainNoFriendRegressionTest {
  private static final Seat SELF = new Seat(0);

  @Test
  void bothSpecialsDoNotMakeSeveralUnprotectedSidesIntoASolo() {
    for (String middle : List.of("D9", "DK")) {
      var seen = CardParser.parseList("SA JK S2 S6 H2 H4 H7 DA " + middle + " D3 C2 C4 C5");
      for (Bid award : List.of(
          new Bid(15, Trump.NO_TRUMP), new Bid(16, Trump.NO_TRUMP),
          new Bid(17, Trump.NO_TRUMP), new Bid(16, Trump.DIAMOND))) {
        var view = new DiscardView(SELF, award, seen);
        var explorer = new DiscardPlanExplorer();
        assertTrue(explorer.explore(view, award).stream().noneMatch(c ->
            c.purpose().route() == DiscardPlanExplorer.Route.CONCEDE
                && c.plan().friend() == SpecialFriend.NONE), award.toString());
        assertNotEquals(SpecialFriend.NONE, new PreparationPlanner().chooseSampled(view, List.of(award)).friend());
        assertNotEquals(SpecialFriend.NONE, new PreparationPlanner().choose(view, award).friend());
      }
    }
  }

  @Test
  void establishedOneLossSoloRemainsAvailableInPreparationAndDirectFriendPolicy() {
    var kept = CardParser.parseList("SA JK SK SQ SJ S10 DA DK DQ H2");
    var buried = CardParser.parseList("H3 H4 C2");
    var seen = new java.util.ArrayList<>(kept);
    seen.addAll(buried);
    var bid = new Bid(16, Trump.NO_TRUMP);
    assertEquals(SpecialFriend.NONE,
        new RuleFriendPolicy().choose(new FriendView(SELF, bid, kept, buried)));
    assertTrue(new DiscardPlanExplorer().explore(new DiscardView(SELF, bid, seen), bid).stream()
        .anyMatch(c -> c.purpose().route() == DiscardPlanExplorer.Route.CONCEDE
            && c.plan().friend() == SpecialFriend.NONE));
  }
}
