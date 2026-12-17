package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.bidding.*;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class AuctionDiagnosticsTest {

  @Test
  void separatesOmittedOffersFromUnselectedAndTimedOutOffers() {
    var a = new BidOffer(new Bid(15, Trump.HEART));
    var b = new BidOffer(new Bid(16, Trump.NO_TRUMP));
    var c = new BidOffer(new Bid(17, Trump.SPADE));
    List<BiddingAction> legal = List.of(a, b, c, BidPass.INSTANCE);
    var trace = new AuctionDiagnostics();
    AuctionDiagnostics.enter(trace);
    try {
      AuctionDiagnostics.offered(List.of(a, b));
      AuctionDiagnostics.screen(legal.stream().filter(BidOffer.class::isInstance)
          .map(BidOffer.class::cast).toList(), List.of(a), offer -> "CEILING_16");
    } finally {
      AuctionDiagnostics.exit();
    }
    assertEquals(List.of("SELECTED", "NOT_SELECTED", "CEILING_16"),
        List.copyOf(trace.outcomes(legal, a).values()));
    trace.stop = AuctionDiagnostics.Stop.HARD_LIMIT;
    assertEquals("HARD_LIMIT", trace.outcomes(legal, a).get(c.bid()));
  }
}
