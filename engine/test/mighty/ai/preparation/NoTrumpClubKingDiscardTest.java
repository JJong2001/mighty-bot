package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.PublicBid;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class NoTrumpClubKingDiscardTest {

  private static final Seat DECLARER = new Seat(2);
  private static final Bid NO_TRUMP = new Bid(17, Trump.NO_TRUMP);
  private static final String HAND = "D6 C3 H4 H8 HQ HA DA HJ CK D9 C9 H7 SA";

  @Test
  void keepsClubKingAndCallsClubAceOnTheSameCandidate() {
    var awarded = new Bid(16, Trump.HEART);
    var history = List.of(awarded, NO_TRUMP);
    var auction = List.of(
        new PublicBid(new Seat(4), new BidOffer(new Bid(15, Trump.SPADE))),
        new PublicBid(new Seat(0), BidPass.INSTANCE),
        new PublicBid(new Seat(1), BidPass.INSTANCE),
        new PublicBid(DECLARER, new BidOffer(awarded)),
        new PublicBid(new Seat(3), BidPass.INSTANCE),
        new PublicBid(new Seat(4), BidPass.INSTANCE));
    var view = new DiscardView(DECLARER, NO_TRUMP, CardParser.parseList(HAND), auction);
    var plan = new PreparationPlanner().choose(view, awarded, history);

    assertEquals(NO_TRUMP, plan.contract(), () -> "Live preparation chose " + plan + routeDiagnostic(view, awarded));
    assertEquals(3, plan.discarded().size());
    assertTrue(plan.discarded().containsAll(CardParser.parseList("D6 D9 C9")),
        () -> "Keep C3 as the low entry to the club ace; plan: " + plan + routeDiagnostic(view, awarded));
    var kept = view.hand().stream().filter(card -> !plan.discarded().contains(card)).toList();
    var friendView =
        DiscardCandidateComparison.friendView(view, plan.contract(), history, kept, plan.discarded());
    var friend = new RuleFriendPolicy().choose(friendView);
    assertEquals(new CardFriend(CardParser.parse("CA")), friend);
    assertEquals(friend, plan.friend());
    assertFalse(RetainedHandEvaluator.losesJokerControl(friendView, friend));
  }

  @Test
  void keepsExistingDiscardWhenDeclarerHasClubAce() {
    assertDiscard(NO_TRUMP, HAND.replace("C9", "CA"), "D6 H4 D9");
  }

  @Test
  void keepsExistingDiscardWhenDeclarerHasJoker() {
    assertDiscard(NO_TRUMP, HAND.replace("C9", "JK"), "D6 CK D9");
  }

  @Test
  void keepsExistingDiscardForSuitedContract() {
    assertDiscard(new Bid(17, Trump.HEART), HAND, "C3 CK C9");
  }

  private static void assertDiscard(Bid bid, String hand, String expected) {
    var view = new DiscardView(DECLARER, bid, CardParser.parseList(hand));
    assertEquals(CardParser.parseList(expected), new RuleDiscardPolicy().choose(view));
  }

  /** Rebuild the live candidate list only on failure, outside the scoring time budget. */
  private static String routeDiagnostic(DiscardView view, Bid awarded) {
    var namedAce = new CardFriend(CardParser.parse("CA"));
    var wanted = CardParser.parseList("D6 D9 C9");
    var plans = new DiscardPlanExplorer().explore(view, awarded).stream()
        .map(DiscardPlanExplorer.Candidate::plan)
        .filter(plan -> plan.contract().equals(NO_TRUMP))
        .toList();
    var acePlans = plans.stream().filter(plan -> plan.friend().equals(namedAce)).toList();
    var exact = acePlans.stream().filter(plan -> plan.discarded().containsAll(wanted)).toList();
    var matchingBurial = plans.stream().filter(plan -> plan.discarded().containsAll(wanted)).toList();
    return "; 17NT candidate count=" + plans.size() + "; CA routes=" + acePlans
        + "; matching burial with CA=" + exact + "; matching burial for any friend=" + matchingBurial;
  }

}
