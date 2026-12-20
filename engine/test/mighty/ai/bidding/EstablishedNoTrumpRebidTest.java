package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.BiddingState;
import mighty.game.observation.BiddingView;
import mighty.game.bidding.LegalBiddingActions;
import mighty.game.bidding.PublicBid;
import mighty.model.Trump;
import mighty.game.deal.DealFormat;
import mighty.game.deal.DealParticipants;
import org.junit.jupiter.api.Test;

class EstablishedNoTrumpRebidTest {
  private static final Seat SELF = new Seat(0);
  private static final Seat RIVAL = new Seat(1);

  private static BiddingState afterSeventeenHearts() {
    var seats = List.of(SELF, RIVAL, new Seat(2), new Seat(3), new Seat(4));
    var auction = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, seats), SELF)
        .submit(new PublicBid(SELF, offer(15, Trump.NO_TRUMP)))
        .submit(new PublicBid(RIVAL, offer(16, Trump.HEART)));
    for (int i = 2; i < seats.size(); i++) {
      auction = auction.submit(new PublicBid(seats.get(i), BidPass.INSTANCE));
    }
    return auction.submit(new PublicBid(SELF, offer(16, Trump.NO_TRUMP)))
        .submit(new PublicBid(RIVAL, offer(17, Trump.HEART)));
  }

  private static BidOffer offer(int points, Trump trump) {
    return new BidOffer(new Bid(points, trump));
  }

  @Test
  void checksEveryCompletedPrefixAgainstTheOriginalBaseline() {
    var baseline = offer(17, Trump.NO_TRUMP);
    var challenger = offer(18, Trump.CLUB);
    var nt = new ContestedSuitAuction.Estimate();
    var clubs = new ContestedSuitAuction.Estimate();
    var totals = Map.<mighty.game.bidding.BiddingAction, ContestedSuitAuction.Estimate>of(
        baseline, nt, challenger, clubs);

    nt.sampleSettlements.addAll(List.of(0, 0, 0));
    clubs.sampleSettlements.addAll(List.of(20, 20, 20));
    assertEquals(challenger, ContestedSuitAuction.confirmedStandingRebid(baseline, challenger, totals));

    nt.sampleSettlements.addAll(List.of(70, 0, 0));
    clubs.sampleSettlements.addAll(List.of(0, 20, 20));
    // Clubs still leads 100 to 70, but no longer has a clear paired gain.
    assertEquals(baseline, ContestedSuitAuction.confirmedStandingRebid(baseline, challenger, totals));
    // Returning to the baseline is not another raise that needs confirmation.
    assertEquals(baseline, ContestedSuitAuction.confirmedStandingRebid(baseline, baseline, totals));
  }

  @Test
  void returnsToSeventeenNoTrumpWhenTheEarlyClubAdvantageDisappears() {
    var auction = afterSeventeenHearts();
    var view = new BiddingView(SELF, CardParser.parseList("SA SK SJ S3 CA CK C7 HA H3 JK"), 40, auction);
    var trace = new AuctionDiagnostics();
    var result = new RuleBiddingPolicy().choose(view, trace);
    var details = "stop=" + trace.stop + " source=" + trace.choice
        + " baseline=" + trace.baseline + " additional=" + trace.additional
        + " basePairs=" + trace.counts.get(AuctionDiagnostics.Counter.BASE_PAIRS.ordinal())
        + " extraPairs=" + trace.counts.get(AuctionDiagnostics.Counter.EXTRA_PAIRS.ordinal())
        + " candidates=" + trace.outcomes(LegalBiddingActions.bidAndPassActions(auction), result);
    System.out.println(details);
    assertEquals(offer(17, Trump.NO_TRUMP), result, details);
  }
}
