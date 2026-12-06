package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.observation.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class ReportedEntryRegressionTest {
  @Test
  void distributedControlsWithCallProtectionAllowOnlyTheBasicEntry() {
    var hand = CardParser.parseList("S6 SA D9 DK DA H7 HA C3 C8 CA");
    var assessment =
        new BiddingHandEvaluator()
            .assess(BiddingHand.from(hand)).stream()
                .filter(a -> a.trump() == Trump.NO_TRUMP)
                .findFirst()
                .orElseThrow();
    assertTrue(assessment.canCompete());
    assertEquals(15, assessment.openingPoints());
    assertEquals(15, assessment.ceilingPoints());
    var seats = java.util.stream.IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var state =
        BiddingState.start(
                new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, seats), seats.get(0))
            .submit(new PublicBid(seats.get(0), new BidOffer(new Bid(14, Trump.DIAMOND))));
    assertEquals(
        new BidOffer(new Bid(15, Trump.NO_TRUMP)),
        new RuleBiddingPolicy().choose(new BiddingView(seats.get(1), hand, 40, state)));
    var raised =
        BiddingState.start(
                new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, seats), seats.get(0))
            .submit(new PublicBid(seats.get(0), new BidOffer(new Bid(16, Trump.DIAMOND))));
    assertEquals(
        BidPass.INSTANCE,
        new RuleBiddingPolicy().choose(new BiddingView(seats.get(1), hand, 40, raised)));
    var joined =
        state
            .submit(new PublicBid(seats.get(1), new BidOffer(new Bid(15, Trump.NO_TRUMP))))
            .submit(new PublicBid(seats.get(2), new BidOffer(new Bid(16, Trump.DIAMOND))));
    for (int seat : List.of(3, 4, 0))
      joined = joined.submit(new PublicBid(seats.get(seat), BidPass.INSTANCE));
    assertEquals(
        BidPass.INSTANCE,
        new RuleBiddingPolicy().choose(new BiddingView(seats.get(1), hand, 40, joined)));
  }

  @Test
  void shortTrumpShapeDoesNotBecomeAnAutomaticHighCompetition() {
    var hand = CardParser.parseList("S3 SQ SA D3 D6 D10 C9 CK H2 JK");
    var seats = java.util.stream.IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var state =
        BiddingState.start(
                new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, seats), seats.get(0))
            .submit(new PublicBid(seats.get(0), new BidOffer(new Bid(14, Trump.HEART))))
            .submit(new PublicBid(seats.get(1), new BidOffer(new Bid(15, Trump.SPADE))))
            .submit(new PublicBid(seats.get(2), new BidOffer(new Bid(17, Trump.HEART))));
    for (int seat : List.of(3, 4, 0))
      state = state.submit(new PublicBid(seats.get(seat), BidPass.INSTANCE));
    var view = new BiddingView(seats.get(1), hand, 40, state);
    assertEquals(BidPass.INSTANCE, new RuleBiddingPolicy().choose(view));
  }

  @Test
  void theNewBasicEntryRequiresRealCallProtectionAndIndependentRecovery() {
    var noCall = BiddingHand.from(CardParser.parseList("S6 SA D9 DK DA H7 HA C4 C8 CA"));
    var noMighty = BiddingHand.from(CardParser.parseList("S6 S9 D9 DK DA H7 HA C3 C8 CA"));
    assertFalse(FlexibleNoTrumpOpening.available(noCall));
    assertFalse(FlexibleNoTrumpOpening.available(noMighty));
  }
}
