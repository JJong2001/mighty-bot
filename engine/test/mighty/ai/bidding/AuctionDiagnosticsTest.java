package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.round.ChipEvaluation;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class AuctionDiagnosticsTest {
  @Test
  void separatesUnsupportedDealsFromSamplingWithoutChangingTheBoundary() {
    var trace = new AuctionDiagnostics();
    AuctionDiagnostics.enter(trace);
    try {
      assertFalse(AuctionDiagnostics.acceptsDeal(0, 0));
      assertFalse(AuctionDiagnostics.acceptsDeal(.25, .25));
      assertTrue(AuctionDiagnostics.acceptsDeal(.25, .24));
      assertEquals(1, trace.counts.get(AuctionDiagnostics.Counter.UNSUPPORTED_DEAL.ordinal()));
      assertEquals(1, trace.counts.get(AuctionDiagnostics.Counter.SAMPLED_OUT.ordinal()));
    } finally {
      AuctionDiagnostics.exit();
    }
  }

  @Test
  void independentDealsSharePublicLedgerAndTraceButNotTheCallerThread() throws Exception {
    var self = new Seat(0);
    var table = new ChipEvaluation.Table(List.of(self), Map.of(self, 27), 3);
    var trace = new AuctionDiagnostics();
    AuctionDiagnostics.enter(trace);
    try (var scoring = ChipEvaluation.bind(table, self);
        var trials = new AuctionTrials(System.nanoTime() + TimeUnit.SECONDS.toNanos(5))) {
      var caller = Thread.currentThread();
      var frame = ChipEvaluation.current();
      var check = trials.submit(() -> Thread.currentThread() != caller
          && AuctionDiagnostics.active() == trace && ChipEvaluation.current() == frame);
      assertTrue(trials.await(check));
      assertSame(frame, ChipEvaluation.current());
    } finally {
      AuctionDiagnostics.exit();
    }
  }

  @Test
  void expiredBatchCannotContributeAnAction() {
    try (var trials = new AuctionTrials(System.nanoTime())) {
      var late = trials.submit(() -> fail("expired trial ran"));
      assertThrows(TimeoutException.class, () -> trials.await(late));
    }
  }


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
