package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Map;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class AuctionHybridWeightsTest {
  private static final Seat SELF = new Seat(0);
  private static final Seat RIVAL = new Seat(1);
  private static final Map<Seat, List<mighty.model.Card>> STRONG = Map.of(RIVAL,
      CardParser.parseList("HA HK HQ HJ H10 H2 SA JK C6 C7"));
  private static final Map<Seat, List<mighty.model.Card>> WEAK = Map.of(RIVAL,
      CardParser.parseList("C2 C3 C4 C5 C6 C7 C8 C9 CJ CQ"));

  @Test
  void sixteenSuitedHybridDistinguishesCompetitiveSupportWithoutFilteringDisguise() {
    var bids = List.of(new PublicBid(RIVAL, new BidOffer(new Bid(16, Trump.HEART))));
    var b = AuctionDealWeights.from(bids, SELF);
    var c = AuctionDealWeights.hybridFrom(bids, SELF);
    assertNotEquals(b.weight(STRONG), c.weight(STRONG));
    assertTrue(c.weight(STRONG) > c.weight(WEAK));
    var bank = c.softenedWeights(List.of(STRONG, WEAK));
    assertTrue(bank.effectiveSampleSize() >= 1.5-1e-12);
    assertTrue(bank.probabilities().get(1) > 0);
  }

  @Test
  void noTrumpAndFifteenSuitedKeepExactlyTheSoftWeights() {
    for (Bid bid : List.of(new Bid(17, Trump.NO_TRUMP), new Bid(15, Trump.HEART))) {
      var bids = List.of(new PublicBid(RIVAL, new BidOffer(bid)));
      assertEquals(AuctionDealWeights.from(bids, SELF).softenedWeights(List.of(STRONG, WEAK)),
          AuctionDealWeights.hybridFrom(bids, SELF).softenedWeights(List.of(STRONG, WEAK)));
    }
  }
}
