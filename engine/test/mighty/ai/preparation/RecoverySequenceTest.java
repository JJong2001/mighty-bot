package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.ai.planning.RecoverySequence;
import mighty.data.CardParser;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class RecoverySequenceTest {

  @Test
  void restoresFriendAndOpeningWhenResumingFromDiscard() {
    var bid = new mighty.game.bidding.Bid(17, Trump.NO_TRUMP);
    var planner = new PreparationPlanner();
    for (var last : List.of("C3", "CA")) {
      var kept = CardParser.parseList("SK SQ SJ S10 S9 DA D2 HA HK " + last);
      var view = new mighty.game.observation.FriendView(new mighty.game.Seat(0), bid, kept,
          CardParser.parseList("C5 C6 C7"));
      var plan = planner.finalNoTrumpFriend(view);
      boolean call = last.equals("C3");
      assertEquals(new mighty.game.friend.CardFriend(CardParser.parse(call ? "SA" : "JK")),
          plan.friend());
      assertEquals(CardParser.parse(call ? "HA" : "S9"), plan.openingLead().orElseThrow());
      assertEquals(call, plan.secondLead().isPresent());
    }
  }

  @Test
  void exploresTheCallWithMightyFriend() {
    var bid = new mighty.game.bidding.Bid(17, Trump.NO_TRUMP);
    var all = CardParser.parseList("SK SQ SJ S10 S9 DA D2 HA HK C3 C5 C6 C7");
    var plans = new DiscardPlanExplorer().explore(new mighty.game.observation.DiscardView(
        new mighty.game.Seat(0), bid, all), bid);
    assertTrue(plans.stream().map(DiscardPlanExplorer.Candidate::plan)
        .anyMatch(p -> p.contract().equals(bid) && p.friend()
            .equals(new mighty.game.friend.CardFriend(CardParser.parse("SA")))
            && p.openingLead().filter(CardParser.parse("HA")::equals).isPresent()
            && p.secondLead().filter(CardParser.parse("C3")::equals).isPresent()));
  }

  @Test
  void usesTheAceWithAnIndependentSuccessor() {
    var nt = Trump.NO_TRUMP;
    var own = CardParser.parseList("SK SQ SJ S10 S9 DA D2 HA HK C3");
    var opening = RecoverySequence.callOpening(own, List.of(), nt).orElseThrow();
    assertEquals(CardParser.parse("HA"), opening);
    var gun = CardParser.parse("C3");
    var left = RecoverySequence.after(own, List.of(), nt, opening, gun);
    assertEquals(3, left.entries().size());
    assertEquals(7, left.winners());
    assertEquals(2,
        RecoverySequence.after(own, List.of(), nt, CardParser.parse("DA"), gun).entries().size());
    assertThrows(IllegalArgumentException.class,
        () -> RecoverySequence.after(own, List.of(), nt, opening, opening));
  }

  @Test
  void rotatesSideAndRequiresTheGun() {
    var own = CardParser.parseList("SK SQ SJ S10 S9 HA H2 DA DK C3");
    assertEquals(CardParser.parse("DA"),
        RecoverySequence.callOpening(own, List.of(), Trump.NO_TRUMP).orElseThrow());
    assertTrue(
        RecoverySequence.callOpening(own.subList(0, 9), List.of(), Trump.NO_TRUMP).isEmpty());
  }
}
