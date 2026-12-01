package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.BiddingState;
import mighty.game.bidding.LegalBiddingActions;
import mighty.game.bidding.PublicBid;
import mighty.game.deal.DealFormat;
import mighty.game.deal.DealParticipants;
import mighty.game.deal.DeckFactory;
import mighty.game.observation.BiddingView;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class RuleBiddingTimeoutTest {
  @Test
  void expiresToPassOnlyWhenPassIsLegal() {
    var bidding = start();
    var deck = DeckFactory.create();
    var policy = new RuleBiddingPolicy(Duration.ZERO);
    var opened = new BiddingView(new Seat(3), deck.subList(30, 40), 40, bidding);
    var fallback = assertInstanceOf(BidOffer.class, policy.choose(opened));
    assertEquals(Bid.MIN_POINTS, fallback.bid().points());
    assertTrue(LegalBiddingActions.bidAndPassActions(bidding).contains(fallback));

    var contested = new BiddingView(new Seat(4), deck.subList(40, 50), 40, afterOpening());
    assertEquals(BidPass.INSTANCE, policy.choose(contested));
  }

  @Test
  void interruptedEvaluationLeavesNoBiddingWorkerAfterTheShortenedLimit() {
    var deck = new ArrayList<>(DeckFactory.create());
    var random = new Random(11);
    random.nextInt(5);
    Collections.shuffle(deck, random);
    var view = new BiddingView(new Seat(4), deck.subList(40, 50), 40, afterOpening());
    var policy = new RuleBiddingPolicy(Duration.ofMillis(100));
    var result = assertTimeout(Duration.ofSeconds(5), () -> policy.choose(view));
    assertTrue(LegalBiddingActions.bidAndPassActions(view.bidding()).contains(result));
    assertTimeout(
        Duration.ofSeconds(5),
        () -> {
          var workers =
              Thread.getAllStackTraces().keySet().stream()
                  .filter(thread -> thread.getName().equals("mighty-bidding"))
                  .toList();
          for (var worker : workers) {
            worker.join(2000);
            assertFalse(worker.isAlive());
          }
        });
  }

  private static BiddingState start() {
    return BiddingState.start(
        new DealParticipants(
            DealFormat.FIVE_PLAYER_OPENING,
            List.of(new Seat(0), new Seat(1), new Seat(2), new Seat(3), new Seat(4))),
        new Seat(3));
  }

  private static BiddingState afterOpening() {
    return start().submit(new PublicBid(new Seat(3), new BidOffer(new Bid(13, Trump.DIAMOND))));
  }
}
