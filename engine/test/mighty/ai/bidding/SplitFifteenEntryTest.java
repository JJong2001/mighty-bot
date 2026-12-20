package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.stream.IntStream;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.observation.BiddingView;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class SplitFifteenEntryTest {
  private static final List<Seat> SEATS = IntStream.range(0, 5).mapToObj(Seat::new).toList();
  private static final Seat ME = SEATS.get(0);
  private static BiddingState start() {
    return BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, SEATS), ME);
  }

  @Test void forcedContractNeedsMoreThanOneLuckyBoard() {
    assertFalse(ContestedSuitAuction.ownFifteenQualified(List.of(-6, -4, -2, 30)));
    assertFalse(ContestedSuitAuction.ownFifteenQualified(List.of(0, 0, 0)));
    assertTrue(ContestedSuitAuction.ownFifteenQualified(List.of(-4, 6, 7, 8)));
  }

  @Test void ownQualificationCannotBeBoughtByALucrativeRivalAward() {
    var awards14 = List.of(0, 0, 0, 0);
    var awards15 = List.of(8, 7, 5, 6);
    assertTrue(ContestedSuitAuction.gainSurvivesWithoutBestPair(awards15, awards14));
    assertFalse(ContestedSuitAuction.ownFifteenQualified(List.of(-10, -2, -6, 8)));
    assertFalse(ContestedSuitAuction.gainSurvivesWithoutBestPair(
        List.of(1, 2, 4), List.of(4, 2, 6)));
  }

  @Test void sameOpponentDecisionKeepsItsRollAcrossOpeningAmounts() {
    var rival = SEATS.get(1);
    var hand = CardParser.parseList("HA HK HQ HJ H10 H7 D2 C3 S3 S4");
    for (int p : List.of(13, 14, 15)) {
      var low = start().submit(new PublicBid(ME, new BidOffer(new Bid(13, Trump.CLUB))));
      var other = start().submit(new PublicBid(ME, new BidOffer(new Bid(p, Trump.CLUB))));
      assertEquals(AuctionContinuation.pairedEntryRoll(new BiddingView(rival,hand,40,low)),
          AuctionContinuation.pairedEntryRoll(new BiddingView(rival,hand,40,other)));
    }
  }

  @Test void incompleteExperimentKeepsFourteenAndDoesNotChangeUnrelatedHands() {
    String flag = "mighty.experimental.splitFifteenEntry";
    String old = System.getProperty(flag);
    try {
      System.setProperty(flag, "true");
      var cards = CardParser.parseList("DK D9 D4 D2 HA H6 CJ C7 S8 S6");
      var view = new BiddingView(ME, cards, 40, start());
      var hand = BiddingHand.from(cards);
      var fourteen = new BidOffer(new Bid(14, Trump.DIAMOND));
      assertEquals(fourteen, PersonalSuitEntry.splitOpening(view,hand,
          PersonalSuitEntry.decision(view,hand).orElseThrow()).orElseThrow());
      var policy = new RuleBiddingPolicy();
      assertEquals(fourteen, policy.chooseUntil(view, System.nanoTime()));
      var diagnostics = new AuctionDiagnostics();
      var chosen = assertInstanceOf(BidOffer.class, policy.choose(view, diagnostics));
      assertEquals(Trump.DIAMOND, chosen.bid().trump());
      assertTrue(List.of(14,15).contains(chosen.bid().points()));
      assertFalse(diagnostics.splitEntry.isEmpty(), "Normal bidding entry must run the split");
      var strongSide = new BiddingView(ME, CardParser.parseList("DK D9 D4 D2 HA CA C7 H6 S8 S6"), 40, start());
      System.setProperty(flag,"false");
      assertEquals(new BidOffer(new Bid(15, Trump.DIAMOND)), policy.choose(strongSide));
      System.setProperty(flag,"true");
      var weak = new BiddingView(ME, CardParser.parseList("DQ D9 D4 D2 HA H6 CJ C7 S8 S6"),
          40, start());
      assertEquals(new BidOffer(new Bid(13, Trump.DIAMOND)), new RuleBiddingPolicy().choose(weak));
    } finally {
      if (old == null) System.clearProperty(flag); else System.setProperty(flag,old);
    }
  }
}
