package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BiddingAction;
import mighty.game.round.RoundResult;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class KittyDevelopmentFifteenTest {
  private static final BidOffer FIFTEEN = new BidOffer(new Bid(15, Trump.NO_TRUMP));
  private static final BidOffer THIRTEEN = new BidOffer(new Bid(13, Trump.SPADE));

  @Test
  void ownSpecialsAndOneCardOfDevelopmentAddOnlyARealComparisonCandidate() {
    var hand = BiddingHand.from(CardParser.parseList("S5 SK SA D3 DA C5 CJ CA H3 JK"));
    var policy = new FirstBidPolicy(hand);
    var legal = List.of(THIRTEEN, FIFTEEN, new BidOffer(new Bid(16, Trump.NO_TRUMP)));
    assertFalse(policy.genuine(FIFTEEN.bid()));
    assertFalse(policy.hasNoTrumpExit(15));
    assertEquals(Optional.of(FIFTEEN), policy.kittyDevelopmentOffer(legal, policy.genuineOffers(legal)));
    assertTrue(policy.kittyDevelopmentOffer(List.of(THIRTEEN), List.of()).isEmpty());
  }

  @Test
  void jokerOrMightyInTheKittyCannotBeAssumed() {
    for (String cards : List.of("S5 SK SA D3 DA C5 CJ CA H3 H4", "S5 SK S4 D3 DA C5 CJ CA H3 JK")) {
      var policy = new FirstBidPolicy(BiddingHand.from(CardParser.parseList(cards)));
      assertTrue(policy.kittyDevelopmentOffer(List.of(FIFTEEN), List.of()).isEmpty());
    }
  }

  @Test
  void collapsedBackrunDisqualifiesKittyOnlyFifteenEvenWithAnAverageGain() {
    var success = new RoundResult(new Seat(0), FIFTEEN.bid(), Optional.empty(),
        Map.of(new Seat(0), 20, new Seat(1), 0, new Seat(2), 0, new Seat(3), 0, new Seat(4), 0), 0);
    var failure = new RoundResult(new Seat(0), FIFTEEN.bid(), Optional.empty(),
        Map.of(new Seat(0), 5, new Seat(1), 15, new Seat(2), 0, new Seat(3), 0, new Seat(4), 0), 0);
    var low = new ContestedSuitAuction.Estimate();
    var high = new ContestedSuitAuction.Estimate();
    for (int i = 0; i < 6; i++) low.add(success, 0, false);
    for (int i = 0; i < 5; i++) high.add(success, 10, false);
    high.add(failure, -2, false);
    var totals = new LinkedHashMap<BiddingAction, ContestedSuitAuction.Estimate>();
    totals.put(THIRTEEN, low);
    totals.put(FIFTEEN, high);
    assertEquals(FIFTEEN,
        ContestedSuitAuction.bestScreenedChoice(totals, Optional.of(FIFTEEN), 6));
    high.risk.record(true, failure);
    assertEquals(THIRTEEN,
        ContestedSuitAuction.bestScreenedChoice(totals, Optional.of(FIFTEEN), 6));
  }

  @Test
  void partialPairsCannotPublishTheKittyDependentOffer() {
    var result = new RoundResult(new Seat(0), FIFTEEN.bid(), Optional.empty(),
        Map.of(new Seat(0), 16, new Seat(1), 4, new Seat(2), 0, new Seat(3), 0, new Seat(4), 0), 0);
    var low = new ContestedSuitAuction.Estimate();
    var high = new ContestedSuitAuction.Estimate();
    var totals = new LinkedHashMap<BiddingAction, ContestedSuitAuction.Estimate>();
    totals.put(THIRTEEN, low);
    totals.put(FIFTEEN, high);
    for (int i = 0; i < 3; i++) {
      low.add(result, 0, false);
      high.add(result, 10, false);
    }
    assertEquals(THIRTEEN,
        ContestedSuitAuction.bestScreenedChoice(totals, Optional.of(FIFTEEN), 2));
    assertEquals(FIFTEEN,
        ContestedSuitAuction.bestScreenedChoice(totals, Optional.of(FIFTEEN), 3));
  }
}
