package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.PublicBid;
import mighty.game.round.ChipEvaluation;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.observation.DiscardView;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class TrumpInsuranceCandidateTest {
  @Test void bothRealConversionLevelsReachTheSameCandidateGenerator() {
    for (int current : List.of(16, 18)) {
      var bid = new Bid(current, Trump.HEART);
      var view = new DiscardView(new Seat(0), bid,
          CardParser.parseList("SA SK SQ HA HK HQ HJ H10 DA JK C2 C3 D2"));
      var candidates = new DiscardPlanExplorer().explore(view, bid);
      assertTrue(candidates.stream().anyMatch(c -> c.plan().contract().equals(bid)));
      assertTrue(candidates.stream().anyMatch(c -> c.plan().contract().equals(new Bid(current+1, Trump.NO_TRUMP))));
    }
  }
  @Test void keepsTheProfitableSeventeenEvenWithAPlannedHeartYield() {
    var bid = new Bid(16, Trump.HEART);
    var seats = java.util.stream.IntStream.range(0,5).mapToObj(Seat::new).toList();
    var a = new ArrayList<PublicBid>();
    a.add(new PublicBid(seats.get(3), new BidOffer(new Bid(13, Trump.DIAMOND))));
    a.add(new PublicBid(seats.get(4), BidPass.INSTANCE));
    a.add(new PublicBid(seats.get(0), new BidOffer(new Bid(15, Trump.HEART))));
    a.add(new PublicBid(seats.get(1), BidPass.INSTANCE));
    a.add(new PublicBid(seats.get(2), new BidOffer(new Bid(15, Trump.NO_TRUMP))));
    a.add(new PublicBid(seats.get(3), BidPass.INSTANCE));
    a.add(new PublicBid(seats.get(0), new BidOffer(bid)));
    a.add(new PublicBid(seats.get(2), BidPass.INSTANCE));
    var view = new DiscardView(seats.get(0), bid,
        CardParser.parseList("JK HA H7 C4 H10 DQ DK CJ C6 H4 CA DA SQ"), a);
    var balances = new LinkedHashMap<Seat,Integer>();
    seats.forEach(seat -> balances.put(seat,40));
    try (var chips = ChipEvaluation.bind(new ChipEvaluation.Table(seats,balances,0),seats.get(0))) {
      var chosen = new PreparationPlanner().choose(view, bid, List.of(bid));
      assertEquals(new Bid(17, Trump.NO_TRUMP), chosen.contract());
    }
  }
}