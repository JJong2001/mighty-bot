package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.BiddingAction;
import mighty.game.bidding.BiddingResult;
import mighty.game.bidding.BiddingRules;
import mighty.game.observation.BiddingView;
import org.junit.jupiter.api.Test;

class AuctionContinuationTest {
  @Test
  void allPassAfterOurOffer() {
    var outcome = run(view -> BidPass.INSTANCE);
    assertFalse(outcome.opponentRaised());
    assertEquals(new BiddingResult(AuctionDisguiseReplay.SELF, AuctionDisguiseReplay.TRUTH), outcome.award());
    assertEquals(List.of(3, 4, 0, 1), outcome.bidding().history().subList(3, 7).stream()
        .map(entry -> entry.seat().index()).toList());
  }

  @Test
  void firstRaiseThenOurPassClosesWithoutReentry() {
    var outcome = run(AuctionDisguiseReplay.scripted(false));
    assertTrue(outcome.opponentRaised());
    assertEquals(new BiddingResult(AuctionDisguiseReplay.SEATS.get(3), AuctionDisguiseReplay.RIVAL_RAISE), outcome.award());
    assertEquals(List.of(3, 4, 0, 1, 2), outcome.bidding().history().subList(3, 8).stream()
        .map(entry -> entry.seat().index()).toList());
  }

  @Test
  void firstRaiseThenOurRebidUsesNewPublicHistoryAndOnlyOwnHand() {
    var deal = AuctionDisguiseReplay.deal(1);
    var outcome = AuctionContinuation.finish(AuctionDisguiseReplay.view(),
        new BidOffer(AuctionDisguiseReplay.TRUTH), deal.hands(), view -> {
          assertEquals(deal.hands().get(view.self()), view.hand());
          if (view.self().equals(AuctionDisguiseReplay.SELF)) {
            assertEquals(AuctionDisguiseReplay.RIVAL_RAISE,
                ((BidOffer) view.bidding().highestBid().orElseThrow().action()).bid());
            assertTrue(BiddingRules.isHigher(AuctionDisguiseReplay.REBID, AuctionDisguiseReplay.RIVAL_RAISE));
          }
          return AuctionDisguiseReplay.scripted(true).apply(view);
        });
    assertEquals(new BiddingResult(AuctionDisguiseReplay.SELF, AuctionDisguiseReplay.REBID), outcome.award());
    assertTrue(outcome.bidding().isFinished());
  }

  @Test
  void openingPassNeverReentersEvenWhenAnOpponentRaises() {
    var outcome = AuctionContinuation.finish(AuctionDisguiseReplay.view(), BidPass.INSTANCE,
        AuctionDisguiseReplay.deal(1).hands(), view -> {
          assertNotEquals(AuctionDisguiseReplay.SELF, view.self());
          return AuctionDisguiseReplay.scripted(true).apply(view);
        });
    assertTrue(outcome.opponentRaised());
    assertEquals(1, outcome.bidding().history().stream()
        .filter(entry -> entry.seat().equals(AuctionDisguiseReplay.SELF)).count());
  }

  @Test
  void truthfulHeartKeepsAnOptionTheClubOfferCannotRecoverAtTheSameHeight() {
    assertTrue(AuctionDisguiseReplay.offers().containsAll(List.of(
        new BidOffer(AuctionDisguiseReplay.TRUTH), new BidOffer(AuctionDisguiseReplay.DISGUISE))));
    assertFalse(mighty.game.bidding.ContractChangeRules.canChange(
        AuctionDisguiseReplay.DISGUISE, AuctionDisguiseReplay.DISGUISE,
        AuctionDisguiseReplay.TRUTH, mighty.game.GamePhase.BEFORE_KITTY));
    assertFalse(mighty.game.bidding.ContractChangeRules.canChange(
        AuctionDisguiseReplay.DISGUISE, AuctionDisguiseReplay.DISGUISE,
        AuctionDisguiseReplay.TRUTH, mighty.game.GamePhase.DISCARD));
  }

  @Test
  void insufficientTimeReturnsLegalPass() {
    var view = AuctionDisguiseReplay.view();
    assertEquals(BidPass.INSTANCE, new RuleBiddingPolicy(Duration.ZERO).choose(view));
    assertEquals(BidPass.INSTANCE, new RuleBiddingPolicy(Duration.ofNanos(1)).choose(view));
  }

  @Test
  void interruptedRebidComparisonKeepsCompletedFifteenNoTrump() {
    var template = AuctionDisguiseReplay.view();
    var seats = template.bidding().participants();
    var standing = new mighty.game.bidding.PublicBid(AuctionDisguiseReplay.SEATS.get(0),
        new BidOffer(new mighty.game.bidding.Bid(15, mighty.model.Trump.SPADE)));
    var state = mighty.game.bidding.BiddingState.start(seats, standing.seat()).submit(standing);
    var view = new BiddingView(AuctionDisguiseReplay.SEATS.get(1),
        mighty.data.CardParser.parseList("S2 DK DQ D8 D5 D3 HJ H8 C7 C4"), 40, state);
    var offer = new BidOffer(new mighty.game.bidding.Bid(15, mighty.model.Trump.NO_TRUMP));
    var published = new AtomicReference<BiddingAction>(BidPass.INSTANCE);
    try {
      assertThrows(CancellationException.class, () -> ContestedSuitAuction.evaluateStanding(
          view, standing, List.of(offer), published, System.nanoTime() + Duration.ofSeconds(30).toNanos(),
          limit -> Thread.currentThread().interrupt()));
      assertEquals(offer, published.get());
    } finally {
      Thread.interrupted();
    }
  }

  private static AuctionContinuation.Outcome run(Function<BiddingView, BiddingAction> policy) {
    return AuctionContinuation.finish(AuctionDisguiseReplay.view(), new BidOffer(AuctionDisguiseReplay.TRUTH),
        AuctionDisguiseReplay.deal(1).hands(), policy);
  }
}
