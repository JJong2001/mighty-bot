package mighty.ai.evaluation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Random;
import java.util.Set;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.PublicBid;
import mighty.game.deal.DeckFactory;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class AuctionPosteriorDealsTest {
  @Test
  void positiveWeightsPreserveTheWholeUnknownDeckAndAreReproducible() {
    var seen = CardParser.parseList("SA JK HA HK H9 S3 S8 D6 C2 C8 D2 C5 H5");
    var unseen = DeckFactory.create().stream().filter(c -> !seen.contains(c)).toList();
    var auction = List.of(new PublicBid(new Seat(1), new BidOffer(new Bid(16, Trump.HEART))),
        new PublicBid(new Seat(2), BidPass.INSTANCE));
    var sampler = AuctionPosteriorDeals.forPublicAuction(unseen, auction).orElseThrow();
    var one = new Random(364L);
    var two = new Random(364L);
    for (int i = 0; i < 32; i++) {
      var draw = sampler.next(one);
      assertEquals(sampler.next(two), draw);
      assertEquals(Set.copyOf(unseen), Set.copyOf(draw));
      assertEquals(40, draw.size());
    }
  }

  @Test
  void doesNotConditionOnOwnBidPassOrUnmappedPosition() {
    var seen = CardParser.parseList("SA JK HA HK H9 S3 S8 D6 C2 C8 D2 C5 H5");
    var unseen = DeckFactory.create().stream().filter(c -> !seen.contains(c)).toList();
    assertTrue(AuctionPosteriorDeals.forPublicAuction(unseen, List.of(
        new PublicBid(new Seat(0), new BidOffer(new Bid(17, Trump.HEART))),
        new PublicBid(new Seat(1), BidPass.INSTANCE))).isEmpty());
    assertTrue(AuctionPosteriorDeals.forPublicAuction(unseen, List.of(
        new PublicBid(new Seat(5), new BidOffer(new Bid(16, Trump.HEART))))).isEmpty());
  }
}