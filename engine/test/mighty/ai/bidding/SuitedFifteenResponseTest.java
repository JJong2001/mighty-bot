package mighty.ai.bidding;

import static mighty.model.Trump.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import mighty.data.CardParser;
import mighty.game.bidding.*;
import mighty.game.deal.DealFormat;
import mighty.game.deal.DealParticipants;
import mighty.game.observation.BiddingView;
import mighty.game.round.ChipEvaluation;
import mighty.game.round.RoundResult;
import org.junit.jupiter.api.Test;

class SuitedFifteenResponseTest {
  private static final BidOffer HEARTS = new BidOffer(new Bid(16, HEART));
  private static final BidOffer CLUBS = new BidOffer(new Bid(16, CLUB));
  private static final String REPLAY = "SA S4 DA HK HQ H7 H4 CA C7 C6";

  private static BiddingView response(String cards) {
    var seats = AuctionDisguiseReplay.SEATS;
    var opening = new PublicBid(seats.get(0), new BidOffer(new Bid(15, DIAMOND)));
    var auction = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, seats),
        seats.get(0)).submit(opening);
    return new BiddingView(seats.get(1), CardParser.parseList(cards), 40, auction);
  }

  private static List<BidOffer> raises(String cards) {
    var view = response(cards);
    var legal = LegalBiddingActions.bidAndPassActions(view.bidding()).stream()
        .filter(BidOffer.class::isInstance).map(BidOffer.class::cast).toList();
    return ContestedSuitAuction.raiseOffers(view, BiddingHand.from(view.hand()),
        view.bidding().highestBid().orElseThrow(), legal);
  }

  @Test void soloAceDoesNotCreateASecondTrumpWinner() {
    assertFalse(raises(REPLAY).contains(CLUBS));
    assertTrue(raises(REPLAY).contains(HEARTS));
    var rotated = raises("SA S4 DA CK CQ C7 C4 HA H7 H6");
    assertFalse(rotated.contains(HEARTS));
    assertTrue(rotated.contains(CLUBS));
  }

  @Test void aShortSuitCanHaveAContinuationOfItsOwn() {
    assertTrue(raises("SA S4 DA HK HQ H7 CA C7 C6 C2").contains(HEARTS));
    assertTrue(raises("SA SK SQ DA DK DQ H2 CA CK C6").contains(CLUBS));
    assertTrue(raises("SA SK SQ DA DK DQ H2 CA C7 C6").contains(CLUBS),
        "established side winners and an independent recovery leave a short-trump route");
    assertFalse(raises("S8 S4 DA HK HQ H7 CA C7 C6 C2").contains(HEARTS),
        "a low side opening does not by itself recover lead after the stopper wins");
  }

  @Test void supplementalRaiseNeedsCompletePairedGainOverPassAndOrdinaryRaise() {
    var policy = new FirstBidPolicy(BiddingHand.from(response(REPLAY).hand()));
    var result = new RoundResult(AuctionDisguiseReplay.SEATS.get(1), HEARTS.bid(), Optional.empty(),
        Map.of(AuctionDisguiseReplay.SEATS.get(0), 4, AuctionDisguiseReplay.SEATS.get(1), 16,
            AuctionDisguiseReplay.SEATS.get(2), 0, AuctionDisguiseReplay.SEATS.get(3), 0,
            AuctionDisguiseReplay.SEATS.get(4), 0), 0);
    var totals = new LinkedHashMap<BiddingAction, ContestedSuitAuction.Estimate>();
    for (var action : List.of(BidPass.INSTANCE, HEARTS, CLUBS)) {
      totals.put(action, new ContestedSuitAuction.Estimate());
    }
    var pass = totals.get(BidPass.INSTANCE);
    var heart = totals.get(HEARTS);
    var club = totals.get(CLUBS);
    for (int i = 1; i <= 3; i++) {
      pass.add(result, -6, false);
      heart.add(result, 0, false);
      club.add(result, i == 1 ? 30 : -1, false);
      assertEquals(i < 3 ? BidPass.INSTANCE : HEARTS,
          ContestedSuitAuction.confirmedSuitedFifteenResponse(
              totals, Optional.empty(), i, policy, BidPass.INSTANCE));
    }
    // Use separate estimates so totals and paired samples always agree.
    club = new ContestedSuitAuction.Estimate();
    totals.put(CLUBS, club);
    for (int i = 0; i < 3; i++) club.add(result, 4, false);
    assertEquals(CLUBS, ContestedSuitAuction.confirmedSuitedFifteenResponse(
        totals, Optional.empty(), 3, policy, BidPass.INSTANCE));
  }

  @Test void liveBidCannotReturnTheUnsupportedClubRaise() {
    var view = response(REPLAY);
    var seats = view.bidding().participants().seats();
    var trace = new AuctionDiagnostics();
    try (var scope = ChipEvaluation.bind(new ChipEvaluation.Table(seats,
        Map.of(seats.get(0), 40, seats.get(1), 40, seats.get(2), 40,
            seats.get(3), 40, seats.get(4), 40), 0), view.self())) {
      var action = new RuleBiddingPolicy().choose(view, trace);
      assertNotEquals(CLUBS, action);
      assertNotEquals("NOT_SELECTED",
          trace.outcomes(LegalBiddingActions.bidAndPassActions(view.bidding()), action).get(CLUBS.bid()));
    }
  }
}