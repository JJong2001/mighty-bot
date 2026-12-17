package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.ai.evaluation.NoTrumpRebidRisk;
import mighty.ai.planning.NamedKingEntryPlan;
import mighty.ai.planning.SuitedReturnPressure;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class FourTrumpReturnCandidateTest {
  @Test void nineOutsideTrumpUsuallyClearInThreeRoundsButFriendCanBeVoid() {
    var pressure = SuitedReturnPressure.forOutside(9);
    assertEquals(3, pressure.usualRounds());
    assertEquals(1, pressure.expectedConcessions(2));
    assertEquals(.93249, pressure.friendMayReturn(), 0.0001);
    assertEquals(.59610, pressure.threeRoundsGivenReturn(), 0.0001);
    assertEquals(0, SuitedReturnPressure.forOutside(0).friendMayReturn());
    assertTrue(SuitedReturnPressure.forOutside(10).threeRoundsGivenReturn()
        < pressure.threeRoundsGivenReturn());
  }

  @Test void jHighFourTrumpCanBeAssessedWithoutTreatingNoTrumpAsTheSameRoute() {
    var award = new Bid(16, Trump.HEART);
    var hand = CardParser.parseList("HJ H10 H8 H5 SA JK DA D5 CA CK D9 C6 S3");
    var view = new DiscardView(new Seat(0), award, hand);
    var named = named(view, award);
    var high = named.stream().filter(c -> c.plan().contract().equals(new Bid(20, Trump.HEART)))
        .findFirst().orElseThrow();
    assertEquals(new CardFriend(CardParser.parse("DK")), high.plan().friend());
    assertTrue(high.plan().openingLead().filter(c -> c.suit() == mighty.model.Suit.DIAMOND).isPresent());
    assertEquals(1, high.estimatedLosses());
    assertTrue(NoTrumpRebidRisk.requiresPreparedConfirmation(award, hand, high.plan()));
    assertTrue(named.stream().noneMatch(c -> c.plan().contract().trump() == Trump.NO_TRUMP));
  }

  @Test void sideWaterAllowsEighteenCandidateWithoutPretendingItIsAFullHand() {
    var award = new Bid(16, Trump.CLUB);
    var view = new DiscardView(new Seat(0), award,
        CardParser.parseList("HJ H10 H8 H5 SA JK DA D5 CA C8 D9 C6 S3"));
    var candidates = named(view, award);
    assertTrue(candidates.stream().anyMatch(c -> c.plan().contract().equals(new Bid(18, Trump.HEART))
        && c.estimatedLosses() == 2));
    assertTrue(candidates.stream().noneMatch(c -> c.plan().contract().equals(new Bid(20, Trump.HEART))));
  }

  @Test void fourSmallTrumpsOfferFifteenButDoNotAutomaticallyOfferFullWithSideWater() {
    var award = new Bid(15, Trump.CLUB);
    var hand = CardParser.parseList("SA JK C2 C3 C4 C5 HA HQ H9 D8 S3 D4 D7");
    var view = new DiscardView(new Seat(0), award, hand);
    var candidates = named(view, award);
    var fifteen = candidates.stream().filter(c -> c.plan().contract().equals(award))
        .findFirst().orElseThrow();
    assertEquals(new CardFriend(CardParser.parse("HK")), fifteen.plan().friend());
    assertEquals(CardParser.parse("H9"), fifteen.plan().openingLead().orElseThrow());
    assertEquals(2, fifteen.estimatedLosses()); // one expected main concession and a side loser
    assertTrue(candidates.stream().noneMatch(c -> c.plan().contract().points() == 20));
  }

  @Test void hasNoFourTrumpRouteWhenOneControlIsMissing() {
    var award = new Bid(15, Trump.CLUB);
    var hand = CardParser.parseList("SA S8 C2 C3 C4 C5 HA HQ H9 D8 S3 D4 D7");
    assertTrue(named(new DiscardView(new Seat(0), award, hand), award).isEmpty());
  }

  private static List<DiscardPlanExplorer.Candidate> named(DiscardView view, Bid bid) {
    return new DiscardPlanExplorer().explore(view,bid).stream()
        .filter(c -> c.plan().reason().equals(NamedKingEntryPlan.ROUTE)).toList();
  }
}