package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.List;
import java.util.Random;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.BiddingState;
import mighty.game.bidding.PublicBid;
import mighty.game.deal.DealFormat;
import mighty.game.deal.DealParticipants;
import mighty.game.observation.BiddingView;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class WeakFifteenExperimentTest {

  private static final List<Seat> SEATS = List.of(
      new Seat(0), new Seat(1), new Seat(2), new Seat(3), new Seat(4));
  private static final String BOUNDARY = "JK D4 S8 DK D10 H8 C3 HJ S3 C2";

  @Test
  void boundaryHasALegalFifteenAtBothHeightsAndCanUseOneRoll() {
    var at13 = view(13, BOUNDARY);
    var at14 = view(14, BOUNDARY);
    var diamond = new BidOffer(new Bid(15, Trump.DIAMOND));
    assertEquals(diamond, candidate(at13));
    assertEquals(diamond, candidate(at14));
    assertEquals(BidPass.INSTANCE, RuleBiddingPolicy.experimentalWeakFifteen(0).choose(at13));
    assertEquals(diamond, RuleBiddingPolicy.experimentalWeakFifteen(10).choose(at13));
    assertEquals(diamond, RuleBiddingPolicy.experimentalWeakFifteen(20).choose(at13));
    assertEquals(BidPass.INSTANCE, RuleBiddingPolicy.experimentalWeakFifteen(10).choose(at14));
    assertEquals(BidPass.INSTANCE, RuleBiddingPolicy.experimentalWeakFifteen(20).choose(at14));
  }

  @Test
  void clearlyWeakAndStrongHandsAreOutsideTheExperiment() {
    assertNull(candidate(view(13, "S3 S6 SJ H2 H4 HJ D2 D5 DQ CK")));
    assertNull(candidate(view(13, "HA HK HQ H5 H3 H2 D4 C6 S3 C2")));
    assertNull(candidate(view(14, "SA SK HA HK H2 H3 DA DK CA JK")));
  }

  @Test
  void normalBidChoiceIsPreserved() {
    var hand = view(13, "HA HK HQ HJ DQ DJ D9 SQ SJ C10");
    var baseline = RuleBiddingPolicy.experimentalWeakFifteen(0).choose(hand);
    assertEquals(new BidOffer(new Bid(15, Trump.HEART)), baseline);
    assertEquals(baseline, RuleBiddingPolicy.experimentalWeakFifteen(10).choose(hand));
    assertEquals(baseline, RuleBiddingPolicy.experimentalWeakFifteen(20).choose(hand));
  }

  @Test
  void noOfferPriorFifteenAndTimeoutDoNotTrigger() {
    assertNull(candidate(view(0, BOUNDARY)));
    assertNull(candidate(view(15, BOUNDARY)));
    assertEquals(BidPass.INSTANCE,
        RuleBiddingPolicy.experimentalWeakFifteen(20, Duration.ZERO).choose(view(13, BOUNDARY)));
  }

  @Test
  void disabledExperimentMatchesTheOrdinaryPassAcrossEligibleHeights() {
    for (int points : new int[] {13, 14}) {
      var turn = view(points, BOUNDARY);
      assertEquals(BidPass.INSTANCE, new RuleBiddingPolicy().choose(turn));
      assertEquals(BidPass.INSTANCE, RuleBiddingPolicy.experimentalWeakFifteen().choose(turn));
      assertEquals(BidPass.INSTANCE, RuleBiddingPolicy.experimentalWeakFifteen(0).choose(turn));
    }
  }

  @Test
  void fixedSeedRollRecoversBothTargetFrequencies() {
    var seeds = new Random(2026);
    int[] selected = new int[3];
    for (int i = 0; i < 10_000; i++) {
      int roll = RuleBiddingPolicy.openingRoll(seeds.nextInt());
      for (int j = 0; j < selected.length; j++) {
        if (WeakFifteenExperiment.accepts(j * 10, roll)) selected[j]++;
      }
    }
    assertArrayEquals(new int[] {0, 981, 1971}, selected);
  }

  private static BidOffer candidate(BiddingView view) {
    return WeakFifteenExperiment.candidate(view, BiddingHand.from(view.hand())).orElse(null);
  }

  private static BiddingView view(int points, String cards) {
    var state = BiddingState.start(
        new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, SEATS), SEATS.get(0));
    if (points != 0) {
      state = state.submit(new PublicBid(SEATS.get(0), new BidOffer(new Bid(points, Trump.HEART))));
    }
    return new BiddingView(state.currentSeat().orElseThrow(), CardParser.parseList(cards), 40, state);
  }
}
