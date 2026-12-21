package mighty.ai.bidding;

import static mighty.model.Trump.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.PublicBid;
import org.junit.jupiter.api.Test;

class NoTrumpRebidPathsTest {
  private static final Bid NT = new Bid(16, NO_TRUMP);
  private static final BidOffer DIAMONDS = new BidOffer(new Bid(17, DIAMOND));
  private static final BidOffer NT_OFFER = new BidOffer(NT);

  private static BiddingHand hand(String cards) {
    return BiddingHand.from(CardParser.parseList(cards));
  }

  @Test void twoControlsOpenTheComparisonWithoutCountingMightyAsAnOrdinaryAce() {
    assertTrue(NoTrumpRebidPaths.eligible(hand("SA S7 H3 HQ HA D2 D8 C4 CQ JK")));
    assertFalse(NoTrumpRebidPaths.eligible(hand("SA S7 S6 H3 HQ D2 D8 C4 CQ JK")));
    assertFalse(NoTrumpRebidPaths.eligible(hand("S2 S7 S6 H3 HQ D2 DA C4 CQ JK")));
  }

  @Test void spadeConversionChangesWhichAceIsMighty() {
    assertTrue(NoTrumpRebidPaths.eligible(hand("SA S8 S2 DA DQ H7 C9 C8 CQ JK")));
    assertFalse(NoTrumpRebidPaths.eligible(hand("SA S8 S2 D3 DQ H7 C9 C8 CQ JK")));
  }

  @Test void mightyOnlyMainKeepsBothTheNoTrumpAndLegalSuitRoute() {
    var options = List.of(NT_OFFER, DIAMONDS);
    for (String cards : List.of("SA DA DK D9 D7 D6 H8 HQ C6 C7",
        "SA DA DQ D9 D7 D6 H8 HQ C6 C7")) {
      assertEquals(options, NoTrumpRebidPaths.offers(hand(cards), options, List.of()));
      assertEquals(List.of(DIAMONDS), NoTrumpRebidPaths.offers(hand(cards), List.of(DIAMONDS), List.of()));
    }
  }

  @Test void preparesBothRoutesUsingOnlyTheTenCardsAndPublicAuction() {
    var self = new Seat(0);
    var rival = new Seat(1);
    var cards = CardParser.parseList("SA DA DK D9 D7 D6 H8 HQ C6 C7");
    var auction = List.of(new PublicBid(self, new BidOffer(new Bid(15, NO_TRUMP))),
        new PublicBid(rival, new BidOffer(new Bid(16, CLUB))), new PublicBid(self, NT_OFFER));
    var old = System.getProperty(NoTrumpRebidPaths.PROPERTY);
    try {
      System.setProperty(NoTrumpRebidPaths.PROPERTY, "false");
      assertTrue(NoTrumpRebidPaths.beforeKitty(cards, NT, NT, self, auction, auction,
          java.util.Optional.of(DIAMONDS.bid())).isEmpty());
      System.setProperty(NoTrumpRebidPaths.PROPERTY, "true");
      var planner = new mighty.ai.preparation.PreparationPlanner();
      var first = planner.beforeKittyContract(cards, NT, NT, self, auction);
      assertTrue(List.of(NT, DIAMONDS.bid()).contains(first));
      try (var ignored = mighty.game.round.ChipEvaluation.withDraw("not visible", "other kitty")) {
        assertEquals(first, planner.beforeKittyContract(cards, NT, NT, self, auction));
      }
    } finally {
      if (old == null) System.clearProperty(NoTrumpRebidPaths.PROPERTY);
      else System.setProperty(NoTrumpRebidPaths.PROPERTY, old);
    }
  }

  @Test void onlyOurActualSixteenNoTrumpAwardAfterTheSuitAttackEnters() {
    var self = new Seat(3);
    var other = new Seat(4);
    var ownOpening = new PublicBid(self, new BidOffer(new Bid(15, NO_TRUMP)));
    var attack = new PublicBid(other, new BidOffer(new Bid(16, HEART)));
    var award = new PublicBid(self, NT_OFFER);
    assertTrue(NoTrumpRebidPaths.matchesAward(NT, self, List.of(ownOpening, attack, award)));
    assertFalse(NoTrumpRebidPaths.matchesAward(NT, self, List.of(ownOpening, award)));
    assertFalse(NoTrumpRebidPaths.matchesAward(NT, other, List.of(ownOpening, attack, award)));
    assertFalse(NoTrumpRebidPaths.matchesAward(NT, self, List.of(attack, ownOpening, award)));
    assertFalse(NoTrumpRebidPaths.matchesAward(new Bid(17, HEART), self, List.of(ownOpening, attack, award)));
  }
}