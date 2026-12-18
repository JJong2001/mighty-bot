package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.PublicBid;
import mighty.game.bidding.PublicContractHistory;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.Context;
import mighty.game.observation.View;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class FullNoTrumpAwardReturnIntentTest {
  private static final String FLAG = "mighty.experimental.friendFullAwardReturn";
  private static final Seat DECLARER = new Seat(0);
  private static final Bid SPADE = new Bid(Bid.MAX_POINTS, Trump.SPADE);
  private static final Bid DIAMOND = new Bid(Bid.MAX_POINTS, Trump.DIAMOND);
  private static final Bid HEART = new Bid(Bid.MAX_POINTS, Trump.HEART);
  private static final Bid CLUB = new Bid(Bid.MAX_POINTS, Trump.CLUB);
  private static final Bid FULL = new Bid(Bid.MAX_POINTS, Trump.NO_TRUMP);
  private static final List<Bid> MULTI = List.of(SPADE, DIAMOND, HEART, FULL);
  private static final List<PublicBid> AWARDED = List.of(new PublicBid(DECLARER, new BidOffer(SPADE)));
  private static final String OPTIONS = "C6 C7 HK H9 DK D9 SQ S9 S8";

  @Test
  void requiresActualAwardFromTheDeclarerAndTheSameHistory() {
    assertEquals(Optional.of(Suit.SPADE),
        PublicContractHistory.awardedFullNoTrumpSuit(MULTI, AWARDED, DECLARER));
    assertTrue(PublicContractHistory.awardedFullNoTrumpSuit(MULTI, List.of(), DECLARER).isEmpty());
    assertTrue(PublicContractHistory.awardedFullNoTrumpSuit(MULTI, AWARDED, new Seat(2)).isEmpty());
    assertTrue(PublicContractHistory.awardedFullNoTrumpSuit(
        List.of(DIAMOND, HEART, FULL), AWARDED, DECLARER).isEmpty());
    assertTrue(PublicContractHistory.awardedFullNoTrumpSuit(
        List.of(SPADE, DIAMOND, HEART), AWARDED, DECLARER).isEmpty());
  }

  @Test
  void usesEvidencedAwardInBothPlayPathsOnlyWhenEnabled() {
    var position = position(MULTI, AWARDED, OPTIONS);
    withFlag(false, () -> returns(position, "HK"));
    withFlag(true, () -> returns(position, "SQ"));
  }

  @Test
  void keepsActualCallSignalAndLegalFallback() {
    withFlag(true, () -> {
      returns(position(List.of(SPADE, CLUB, HEART, FULL), AWARDED, OPTIONS), "C7");
      returns(position(MULTI, AWARDED, "C6 C7 HK H9 DK D9 H8 H7 H6"), "HK");
      returns(position(MULTI, List.of(), OPTIONS), "HK");
    });
  }

  @Test
  void keepsRepeatedEighteenAndFullSignalForLowerAward() {
    var bought = new Bid(16, Trump.NO_TRUMP);
    var explicit = List.of(bought, new Bid(18, Trump.DIAMOND), DIAMOND, HEART, FULL);
    withFlag(true, () -> returns(position(
        explicit, List.of(new PublicBid(DECLARER, new BidOffer(bought))), OPTIONS), "DK"));
  }

  @Test
  void doesNotForceMightyFriendToOvertakeDeclarerKingJustBecauseItHoldsAce() {
    var first = row(1, Trump.CLUB, p(0, "HA"), p(1, "H4"), p(2, "H5"), p(3, "H6"), p(4, "H7"));
    var v = view(1, 0, Trump.CLUB, 16, "SA CA C2 H2 H3 D3 D4 D5 S4", "",
        new CardFriend(card("SA")), UnrevealedFriend.INSTANCE, List.of(first), List.of(p(0, "CK")));
    withFlag(true, () -> returns(v, "C2"));
  }

  private static View position(List<Bid> bids, List<PublicBid> auction, String retained) {
    var first = row(1, Trump.NO_TRUMP, p(0, "C2"), p(1, "CA"), p(2, "C3"), p(3, "C4"), p(4, "C5"));
    var base = view(1, 0, Trump.NO_TRUMP, 20, retained, "",
        new CardFriend(card("CA")), new RevealedFriend(new Seat(1)), List.of(first), List.of());
    var c = base.context();
    return new View(base.self(), base.privateInfo(), base.role(), FULL, base.friendSelection(),
        new Context(c.playOrder(), c.declarer(), c.friendStatus(), c.history(), bids, auction), base.trick());
  }

  private static void returns(View v, String expected) {
    var p = new RulePlayPolicy();
    assertEquals(card(expected), p.choose(v).card());
    assertEquals(card(expected), p.chooseForContractTrial(v).card());
  }

  private static void withFlag(boolean enabled, Runnable test) {
    String old = System.getProperty(FLAG);
    try {
      System.setProperty(FLAG, Boolean.toString(enabled));
      test.run();
    } finally {
      if (old == null) System.clearProperty(FLAG);
      else System.setProperty(FLAG, old);
    }
  }
}
