package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.stream.IntStream;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.observation.BiddingView;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class HeartContestTest {
  static final List<Card> RIVAL = List.copyOf(CardParser.parseList("HK HQ HJ H10 H9 H8 H7 H6 CA C3"));

  static BiddingState afterSeventeenNoTrump() {
    var seats = IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var state = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, seats), seats.get(0));
    for (int level = 15; level <= 17; level++) {
      state = state.submit(new PublicBid(seats.get(0), new BidOffer(new Bid(level, Trump.NO_TRUMP))));
      if (level < 17)
        state = state.submit(new PublicBid(seats.get(1), new BidOffer(new Bid(level + 1, Trump.HEART))));
      if (level == 15)
        for (int i = 2; i < 5; i++) state = state.submit(new PublicBid(seats.get(i), BidPass.INSTANCE));
    }
    return state;
  }

  @Test
  void eightConnectedHeartsWithSideAceContestSeventeenNoTrump() {
    var state = afterSeventeenNoTrump();
    assertEquals(new Seat(1), state.currentSeat().orElseThrow());
    var view = new BiddingView(new Seat(1), RIVAL, 40, state);
    assertEquals(new BidOffer(new Bid(18, Trump.HEART)), new RuleBiddingPolicy().choose(view));
  }
}
