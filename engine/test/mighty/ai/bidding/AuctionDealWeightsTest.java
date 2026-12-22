package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class AuctionDealWeightsTest {
  private static final Seat SELF = new Seat(0);
  private static final Seat OTHER = new Seat(1);
  private static final Seat THIRD = new Seat(2);

  @Test
  void suitedAuctionPrefersSeveralWaysToSupportTheSuitWithoutExcludingBluffs() {
    var evidence = AuctionDealWeights.from(List.of(offer(OTHER, 16, Trump.HEART)), SELF);
    double longHearts = evidence.weight(Map.of(OTHER, CardParser.parseList(
        "H2 H3 H4 H6 H8 H9 HJ CA D7 S8")));
    double controlHearts = evidence.weight(Map.of(OTHER, CardParser.parseList(
        "HA HK HJ H7 SA JK C5 C9 D3 S8")));
    double differentSuit = evidence.weight(Map.of(OTHER, CardParser.parseList(
        "C2 C3 C4 C6 C8 C9 CJ H8 D7 S8")));
    assertTrue(longHearts > differentSuit);
    assertTrue(controlHearts > differentSuit);
    assertTrue(differentSuit > 0);
  }

  @Test
  void noTrumpPrefersCombinedIndependentTopsNotASinglePrespecifiedCard() {
    var evidence = AuctionDealWeights.from(List.of(offer(OTHER, 17, Trump.NO_TRUMP)), SELF);
    double winners = evidence.weight(Map.of(OTHER, CardParser.parseList(
        "HA HK HQ CA CK DA C9 D6 S8 S9")));
    double waterWithMighty = evidence.weight(Map.of(OTHER, CardParser.parseList(
        "SA H2 H3 H8 C4 C9 D3 D7 S8 S9")));
    assertTrue(winners > waterWithMighty);
    assertTrue(waterWithMighty > 0);
  }

  @Test
  void ignoresOwnBidsPassesAndLowOffersAndAvoidsCountingOneBidderTwice() {
    var none = AuctionDealWeights.from(List.of(offer(THIRD, 14, Trump.DIAMOND),
        offer(SELF, 15, Trump.HEART), new PublicBid(OTHER, BidPass.INSTANCE)), SELF);
    assertFalse(none.hasEvidence());
    assertEquals(1.0, none.weight(Map.of()));

    var high = offer(OTHER, 17, Trump.SPADE);
    var newest = AuctionDealWeights.from(List.of(high), SELF);
    var repeated = AuctionDealWeights.from(List.of(offer(OTHER, 15, Trump.DIAMOND), high), SELF);
    var holdings = Map.of(OTHER, CardParser.parseList("DA SK SQ SJ S10 H3 H8 D7 C5 C9"));
    assertTrue(newest.hasEvidence());
    assertEquals(newest.weight(holdings), repeated.weight(holdings));
  }

  @Test
  void bankNormalizesKeepsPositiveSupportAndShrinksConcentratedEvidence() {
    var evidence = AuctionDealWeights.from(List.of(offer(OTHER, 17, Trump.HEART),
        offer(THIRD, 18, Trump.DIAMOND)), SELF);
    var high = Map.of(OTHER, CardParser.parseList("HA HK HQ HJ H10 H2 SA JK C6 C7"),
        THIRD, CardParser.parseList("DA DK DQ DJ D10 D2 CA CK S6 S7"));
    var low = Map.of(OTHER, CardParser.parseList("C2 C3 C4 C5 C6 C7 C8 C9 CJ CQ"),
        THIRD, CardParser.parseList("S2 S3 S4 S5 S6 S7 S8 S9 SJ SQ"));
    var deals = List.of(high, low, low, low, low, low, low, low);
    var bank = evidence.softenedWeights(deals);
    assertEquals(bank, evidence.softenedWeights(deals));
    assertEquals(1, bank.probabilities().stream().mapToDouble(Double::doubleValue).sum(), 1e-12);
    assertTrue(bank.effectiveSampleSize() >= .75 * deals.size() - 1e-12);
    assertTrue(bank.probabilities().stream().allMatch(p -> p > 0));
    double rawRatio = evidence.weight(high) / evidence.weight(low);
    double softRatio = bank.probabilities().get(0) / bank.probabilities().get(1);
    assertTrue(softRatio > 1 && softRatio < rawRatio);
    var uniform = AuctionDealWeights.from(List.of(), SELF).softenedWeights(deals);
    assertEquals(deals.size(), uniform.effectiveSampleSize(), 1e-12);
  }

  private static PublicBid offer(Seat seat, int points, Trump trump) {
    return new PublicBid(seat, new BidOffer(new Bid(points, trump)));
  }
}
