package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;
import static mighty.model.Trump.*;

import java.util.List;
import java.util.Map;
import mighty.data.CardParser;
import mighty.game.bidding.*;
import mighty.game.deal.DealFormat;
import mighty.game.deal.DealParticipants;
import mighty.game.observation.BiddingView;
import org.junit.jupiter.api.Test;

class FifteenNoTrumpDefenseTest {
  private static final BidOffer NT = new BidOffer(new Bid(16, NO_TRUMP));
  private static final BidOffer DIAMONDS = new BidOffer(new Bid(17, DIAMOND));

  private BiddingView view(String cards, Bid opening, Bid rival) {
    var seats = AuctionDisguiseReplay.SEATS;
    var state = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, seats), seats.get(0))
        .submit(new PublicBid(seats.get(0), new BidOffer(opening)))
        .submit(new PublicBid(seats.get(1), new BidOffer(rival)));
    for (int i = 2; i < 5; i++) state = state.submit(new PublicBid(seats.get(i), BidPass.INSTANCE));
    return new BiddingView(seats.get(0), CardParser.parseList(cards), 40, state);
  }

  private List<BidOffer> candidates(String cards) {
    var v = view(cards, new Bid(15, NO_TRUMP), new Bid(16, CLUB));
    var hand = BiddingHand.from(v.hand());
    var legal = LegalBiddingActions.bidAndPassActions(v.bidding()).stream()
        .filter(BidOffer.class::isInstance).map(BidOffer.class::cast).toList();
    assertTrue(RuleBiddingPolicy.defendingFifteenNoTrump(v, v.bidding().highestBid().orElseThrow()));
    assertTrue(new FirstBidPolicy(hand).genuineOffers(legal).isEmpty());
    return RuleBiddingPolicy.defenseOffers(v, hand, EarlyAuctionPlan.assess(hand), legal);
  }

  @Test void jokerAndTwoIndependentRunsCanEnterAtFifteen() {
    var hand = BiddingHand.from(CardParser.parseList("S3 SQ SK D2 DK DA H4 H6 C5 JK"));
    assertTrue(new FirstBidPolicy(hand).genuineOffers(
        List.of(new BidOffer(new Bid(15, NO_TRUMP)))).contains(new BidOffer(new Bid(15, NO_TRUMP))));
    assertFalse(FlexibleNoTrumpOpening.available(
        BiddingHand.from(CardParser.parseList("S3 SJ SK D2 DK DA H4 H6 C5 JK"))));
  }

  @Test void shortTrumpWithoutSideEntryCannotRaiseOnJokerAlone() {
    var seats = AuctionDisguiseReplay.SEATS;
    var opening = new PublicBid(seats.get(0), new BidOffer(new Bid(15, HEART)));
    var state = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, seats),
        seats.get(0)).submit(opening);
    var cards = CardParser.parseList("S9 S10 SA D7 D8 D10 H10 C8 CJ JK");
    var v = new BiddingView(seats.get(1), cards, 40, state);
    assertTrue(ContestedSuitAuction.raiseOffers(v, BiddingHand.from(cards), opening,
        List.of(new BidOffer(new Bid(16, SPADE)))).isEmpty());
  }

  @Test void switchingMightyToTrumpAceCannotAlsoCoverTwoMissingHonors() {
    var v = view("SA SJ S9 S3 HA H3 CA CK C7 JK", new Bid(15, NO_TRUMP), new Bid(16, HEART));
    var seats = AuctionDisguiseReplay.SEATS;
    var state = v.bidding().submit(new PublicBid(seats.get(0), NT))
        .submit(new PublicBid(seats.get(1), new BidOffer(new Bid(17, HEART))));
    var legal = LegalBiddingActions.bidAndPassActions(state).stream()
        .filter(BidOffer.class::isInstance).map(BidOffer.class::cast).toList();
    for (var rank : List.of("SJ", "SQ")) {
      var cards = CardParser.parseList("SA " + rank + " S9 S3 HA H3 CA CK C7 JK");
      var turn = new BiddingView(seats.get(0), cards, 40, state);
      var offers = ContestedSuitAuction.raiseOffers(
          turn, BiddingHand.from(cards), state.highestBid().orElseThrow(), legal);
      assertTrue(offers.contains(new BidOffer(new Bid(17, NO_TRUMP))));
      assertEquals(rank.equals("SQ"), offers.contains(new BidOffer(new Bid(18, SPADE))));
    }
  }

  @Test void doubleControlKeepsBothRoutes() {
    var offers = candidates("H2 HQ DA D2 JK SA SQ C9 D10 H3");
    assertEquals(2, offers.size());
    assertTrue(offers.containsAll(List.of(NT, DIAMONDS)));
  }

  @Test void suitPlanDoesNotInventNoTrumpControl() {
    assertEquals(List.of(DIAMONDS), candidates("DK D3 D8 D7 D6 H9 CA DQ SJ S3"));
  }

  @Test void otherAuctionsAreUnaffected() {
    String cards = "DK D3 D8 D7 D6 H9 CA DQ SJ S3";
    for (var v : List.of(view(cards, new Bid(15, HEART), new Bid(16, CLUB)),
        view(cards, new Bid(15, NO_TRUMP), NT.bid()))) {
      assertFalse(RuleBiddingPolicy.defendingFifteenNoTrump(v, v.bidding().highestBid().orElseThrow()));
    }
  }

  @Test void pressureRequiresALongSuitAndTheRightAuction() {
    var hand = BiddingHand.from(CardParser.parseList("HJ CJ S9 H7 H5 D9 D8 H9 H8 C3"));
    var previous = new Bid(15, NO_TRUMP);
    var hearts = new Bid(16, HEART);
    assertTrue(ContestedSuitAuction.plausiblePressure(hand, previous, hearts));
    assertFalse(ContestedSuitAuction.plausiblePressure(hand, previous, new Bid(16, CLUB)));
    assertFalse(ContestedSuitAuction.plausiblePressure(hand, new Bid(15, CLUB), hearts));
    assertFalse(ContestedSuitAuction.plausiblePressure(hand, previous, NT.bid()));
  }

  @Test void pressureIsSimulatedAgainstOurOpeningOnly() {
    var seats = AuctionDisguiseReplay.SEATS;
    var state = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, seats), seats.get(0))
        .submit(new PublicBid(seats.get(0), new BidOffer(new Bid(15, NO_TRUMP))));
    var cards = CardParser.parseList("C9 H5 S2 HK D8 H2 H8 SJ H3 C7");
    var v = new BiddingView(seats.get(1), cards, 40, state);
    assertEquals(new BidOffer(new Bid(16, HEART)),
        ContestedSuitAuction.pressureResponse(seats.get(0), ignored -> BidPass.INSTANCE).apply(v));
    assertEquals(BidPass.INSTANCE, new RuleBiddingPolicy().choose(v));
  }

  @Test void controlChangesEvidenceRequiredForOurRebid() {
    var mighty = BiddingHand.from(CardParser.parseList("DK D3 D8 D7 D6 H9 CA DQ SA S3"));
    var joker = BiddingHand.from(CardParser.parseList("DK D3 D8 D7 D6 H9 CA DQ JK S3"));
    var both = BiddingHand.from(CardParser.parseList("DK D3 D8 D7 D6 H9 CA DQ JK SA"));
    var pass = new ContestedSuitAuction.Estimate();
    var raise = new ContestedSuitAuction.Estimate();
    var totals = Map.<BiddingAction, ContestedSuitAuction.Estimate>of(BidPass.INSTANCE, pass, NT, raise);
    pass.sampleSettlements.addAll(List.of(0, 0, 0, 0, 0, 0));
    raise.sampleSettlements.addAll(List.of(-10, -10, 10, 10, 1, 10));
    raise.bidderIsAlly().settlement = 11;
    assertEquals(BidPass.INSTANCE, ContestedSuitAuction.confirmedDefense(totals, mighty));
    assertEquals(NT, ContestedSuitAuction.confirmedDefense(totals, joker));
    raise.sampleSettlements.set(4, -1);
    raise.bidderIsAlly().settlement = 9;
    assertEquals(BidPass.INSTANCE, ContestedSuitAuction.confirmedDefense(totals, joker));
    assertEquals(NT, ContestedSuitAuction.confirmedDefense(totals, both));
  }

  @Test void singleJackpotCannotJustifyTheRaise() {
    var hand = BiddingHand.from(CardParser.parseList("DK D3 D8 D7 D6 H9 CA DQ SJ S3"));
    var pass = new ContestedSuitAuction.Estimate();
    var raise = new ContestedSuitAuction.Estimate();
    var totals = Map.<BiddingAction, ContestedSuitAuction.Estimate>of(BidPass.INSTANCE, pass, NT, raise);
    pass.sampleSettlements.addAll(List.of(0, 0));
    raise.sampleSettlements.addAll(List.of(4, 4));
    raise.bidderIsAlly().settlement = 8;
    assertEquals(BidPass.INSTANCE, ContestedSuitAuction.confirmedDefense(totals, hand));
    pass.sampleSettlements.add(0);
    raise.sampleSettlements.add(80);
    raise.bidderIsAlly().settlement = 88;
    assertEquals(BidPass.INSTANCE, ContestedSuitAuction.confirmedDefense(totals, hand));
    raise.sampleSettlements.set(2, 4);
    raise.bidderIsAlly().settlement = 12;
    assertEquals(NT, ContestedSuitAuction.confirmedDefense(totals, hand));
  }
}
