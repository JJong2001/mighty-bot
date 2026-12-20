package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.stream.IntStream;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.observation.BiddingView;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class PersonalSuitEntryTest {
  private static final List<Seat> seats = IntStream.range(0, 5).mapToObj(Seat::new).toList();
  private static final Seat me = seats.get(0);
  private static final BiddingState start =
      BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, seats), me);
  private static BiddingView opening(String cards) {
    var hand = CardParser.parseList(cards);
    assertEquals(10, hand.size());
    return new BiddingView(me, hand, 40, start);
  }

  @Test void weakHandsOpenAtThirteen() {
    for (String cards : List.of(
        "CA CJ D2 D4 D6 DJ H8 HQ S10 SJ", "CJ D3 DA H10 H2 H4 HQ S2 S5 S6",
        "C2 C5 D2 D4 D9 DJ H6 HA S3 S5", "D2 D9 DJ DQ H10 H4 H6 S4 S5 SK",
        "CQ D3 D4 H3 HA HJ S6 S7 S8 SQ", "C2 D2 D7 DQ H9 HA S5 S6 S7 SJ",
        "C3 C9 CJ CQ D10 D3 DA H4 H7 S6", "DQ D9 D8 D4 D2 C5 C6 H8 S2 S3",
        "DK D9 D8 D4 C5 C6 H8 H9 S2 S3")) {
      var action = new RuleBiddingPolicy().choose(opening(cards));
      assertEquals(13, assertInstanceOf(BidOffer.class, action).bid().points(), cards);
    }
  }

  @Test void preserveOtherPlans() {
    for (String cards : List.of("DA D9 D8 D4 C5 C6 H8 H9 S2 S3",
        "DQ D9 D8 D4 C5 C6 H8 H9 S2 JK", "DQ D9 D8 D4 C5 C6 H8 H9 S2 SA",
        "DQ D9 D8 D4 CA C6 C7 C8 S2 S3", "DK D9 D8 D4 D3 CA H8 H9 S2 S3")) {
      var v = opening(cards);
      assertTrue(PersonalSuitEntry.decision(v, BiddingHand.from(v.hand())).isEmpty(), cards);
    }
  }

  @Test void stopAfterOpening() {
    for (String cards : List.of("DQ D9 D8 D4 D2 CA C6 H8 S2 S3",
        "DK D9 D8 D4 CA C6 H8 H9 S2 S3", "DQ D9 D8 D4 D2 CA C6 HA S2 S3",
        "DQ D9 D8 D4 C5 C6 H8 H9 S2 S3")) {
      var v = opening(cards);
      var initial = new RuleBiddingPolicy().choose(v);
      int points = cards.contains("HA") ? 15 : cards.contains("CA") ? 14 : 13;
      assertEquals(new BidOffer(new Bid(points, Trump.DIAMOND)), initial, cards);
      var state = start.submit(new PublicBid(me, initial))
          .submit(new PublicBid(seats.get(1), new BidOffer(new Bid(points+1, Trump.CLUB))));
      for (int i=2;i<5;i++) state=state.submit(new PublicBid(seats.get(i),BidPass.INSTANCE));
      var reply = new BiddingView(me, v.hand(), 40, state);
      assertEquals(BidPass.INSTANCE, new RuleBiddingPolicy().choose(reply));
      assertEquals(BidPass.INSTANCE, AuctionContinuation.lightPolicy(me).apply(reply));
    }
  }

  @Test void specialCardsTakePriorityOverSideWinners() {
    for (String base : List.of("DQ D9 D8 D4 C5 C6 H8 H9 S2", "DK D9 D8 D4 C5 C6 H8 H9 S2",
        "DQ D9 D8 D4 D2 C5 C6 H8 S2", "SQ S9 S8 S4 C5 C6 H8 H9 D2",
        "SQ S9 S8 S4 S2 C5 C6 H8 D2", "DJ D10 D8 D4 D2 C5 C6 H8 S2",
        "D10 D9 D8 D4 D2 C5 C6 H8 S2")) {
      var suit = base.startsWith("S") ? Trump.SPADE : Trump.DIAMOND;
      var ordinary = opening(base + " CA");
      var single = PersonalSuitEntry.decision(ordinary, BiddingHand.from(ordinary.hand()));
      assertTrue(((BidOffer) single.orElseThrow()).bid().points() < 15);
      for (String special : List.of("JK", suit == Trump.SPADE ? "DA" : "SA")) {
        var v = opening(base + " " + special);
        var h = BiddingHand.from(v.hand());
        assertFalse(CandidateResources.from(h, suit).hasSideOpening());
        assertTrue(PersonalSuitEntry.decision(v, h).isEmpty());
        var legal = LegalBiddingActions.bidAndPassActions(start).stream()
            .filter(BidOffer.class::isInstance).map(BidOffer.class::cast).toList();
        var policy = new FirstBidPolicy(h);
        assertTrue(policy.openingOffers(policy.genuineOffers(legal))
            .contains(new BidOffer(new Bid(15, suit))));
      }
    }
  }
  @Test void lengthBelowKingControlsEntry() {
    for (String top : List.of("DQ D9", "DJ D10", "DJ D9", "D10 D9", "D9 D7")) {
      for (String side : List.of("C5", "CA")) {
        var five = opening(top + " D8 D4 D2 C6 H8 HQ S2 " + side);
        var four = opening(top + " D8 D4 S3 C6 H8 HQ S2 " + side);
        assertEquals(new BidOffer(new Bid(side.equals("CA") ? 14 : 13, Trump.DIAMOND)),
            new RuleBiddingPolicy().choose(five));
        assertEquals(new BidOffer(new Bid(13, Trump.DIAMOND)), new RuleBiddingPolicy().choose(four));
      }
    }
  }
}
