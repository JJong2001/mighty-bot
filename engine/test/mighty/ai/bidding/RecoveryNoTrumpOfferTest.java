package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.DealFormat;
import mighty.game.deal.DealParticipants;
import mighty.game.observation.BiddingView;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class RecoveryNoTrumpOfferTest {
  private static final BidOffer NT = new BidOffer(new Bid(15, Trump.NO_TRUMP));
  private static final String SHED = "SA HA HK HQ H2 D4 S2 S5 S8 S9";
  private static final String TOSS = "SA JK HA HK HQ HJ D4 S2 S5 S8";

  @Test
  void oneTrickCandidateNeedsOwnedMightyAndALowSingletonThatIsNotAGun() {
    assertEquals(Optional.of(NT), candidate(response(SHED, 15, Trump.DIAMOND, 3)));
    assertTrue(candidate(response(SHED.replace("D4", "C3"), 15, Trump.DIAMOND, 3)).isEmpty());
    assertTrue(candidate(response(SHED.replace("SA", "C8"), 15, Trump.DIAMOND, 3)).isEmpty());
    assertTrue(candidate(response(SHED.replace("HQ", "HJ"), 15, Trump.DIAMOND, 3)).isEmpty());
  }

  @Test
  void plannedTossNeedsPublicSideEvidenceAndAnEstablishedIndependentRun() {
    assertEquals(Optional.of(NT), candidate(response(TOSS, 15, Trump.DIAMOND, 4)));
    assertTrue(candidate(response(TOSS, 14, Trump.DIAMOND, 4)).isEmpty());
    assertTrue(candidate(response(TOSS, 15, Trump.CLUB, 4)).isEmpty());
    assertTrue(candidate(response(TOSS.replace("HJ", "H2"), 15, Trump.DIAMOND, 4)).isEmpty());
    assertTrue(candidate(response(TOSS.replace("S8", "CA"), 15, Trump.DIAMOND, 4)).isEmpty());
  }

  @Test
  void addsOnlyAnExtraLegalFirstResponseRatherThanReplacingCandidatesOrForcingAnOpening() {
    var response = response(SHED, 15, Trump.DIAMOND, 2);
    assertTrue(RuleBiddingPolicy.recoveryNoTrumpOffer(response, legal(response), List.of(NT)).isEmpty());
    var sixteen = new BidOffer(new Bid(16, Trump.NO_TRUMP));
    var overSixteen = response(SHED, 16, Trump.DIAMOND, 2);
    assertEquals(Optional.of(sixteen), candidate(overSixteen));
    assertEquals(Optional.of(sixteen), candidate(response(TOSS, 16, Trump.DIAMOND, 4)));
    assertTrue(candidate(response(SHED, 16, Trump.NO_TRUMP, 2)).isEmpty());
    assertTrue(candidate(response(SHED, 17, Trump.DIAMOND, 2)).isEmpty());
    assertTrue(RuleBiddingPolicy.recoveryNoTrumpOffer(
        overSixteen, legal(overSixteen), List.of(sixteen)).isEmpty());
    assertEquals(Optional.of(sixteen), RuleBiddingPolicy.recoveryNoTrumpOffer(
        overSixteen, legal(overSixteen), List.of(new BidOffer(new Bid(17, Trump.NO_TRUMP)))));
    var seats = IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var opening = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, seats), seats.get(2));
    assertTrue(candidate(new BiddingView(seats.get(2), CardParser.parseList(SHED), 40, opening)).isEmpty());
    var ownBid = response.bidding().submit(new PublicBid(response.self(), new BidOffer(new Bid(16, Trump.HEART))));
    var rival = ownBid.currentSeat().orElseThrow();
    var raised = ownBid.submit(new PublicBid(rival, new BidOffer(new Bid(17, Trump.SPADE))));
    while (!raised.currentSeat().orElseThrow().equals(response.self())) {
      raised = raised.submit(new PublicBid(raised.currentSeat().orElseThrow(), BidPass.INSTANCE));
    }
    assertTrue(candidate(new BiddingView(response.self(), response.hand(), 40, raised)).isEmpty());
  }

  private static Optional<BidOffer> candidate(BiddingView view) {
    return RuleBiddingPolicy.recoveryNoTrumpOffer(view, legal(view), List.of());
  }

  private static List<BidOffer> legal(BiddingView view) {
    return LegalBiddingActions.bidAndPassActions(view.bidding()).stream().filter(BidOffer.class::isInstance)
        .map(BidOffer.class::cast).toList();
  }

  private static BiddingView response(String hand, int points, Trump trump, int selfIndex) {
    var seats = IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var rival = seats.get((selfIndex + 4) % 5);
    var state = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, seats), rival)
        .submit(new PublicBid(rival, new BidOffer(new Bid(points, trump))));
    return new BiddingView(seats.get(selfIndex), CardParser.parseList(hand), 40, state);
  }
}
