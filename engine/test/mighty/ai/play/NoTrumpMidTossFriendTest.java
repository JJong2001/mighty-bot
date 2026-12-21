package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.ai.play.friend.FriendStrategy;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.PublicBid;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.Context;
import mighty.game.observation.View;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class NoTrumpMidTossFriendTest {
  private static final String FLAG = "mighty.experimental.noTrumpMidTossFriend";
  private static final Seat FRIEND = new Seat(1);

  @Test
  void usesPubliclyPromotedTopBeforeReturningTheLowCallSuit() {
    withFlag(() -> {
      var cash = decision(observe(false, true, true));
      assertEquals(card("CJ"), cash.action().card());
      assertTrue(cash.reason().contains("내 입찰 문양"));

      var back = decision(observe(true, true, false));
      assertEquals(card("H6"), back.action().card());
      assertTrue(back.reason().contains("추가 승구"));
    });
  }

  @Test
  void doesNotForceContinuationWithoutThePublicBidOrReturnCard() {
    withFlag(() -> {
      assertFalse(decision(observe(false, false, true)).reason().contains("내 입찰 문양"));
      assertFalse(decision(observe(false, true, false)).reason().contains("내 입찰 문양"));
    });
  }

  private static PlayDecision decision(View view) {
    var facts = new PlayFacts(view);
    return new FriendStrategy().choose(view, facts, facts.legalActions());
  }

  private static View observe(boolean cashed, boolean bidSignal, boolean returnCard) {
    var history = new java.util.ArrayList<>(List.of(
        row(1, Trump.NO_TRUMP, p(0, "CA"), p(1, "C9"), p(2, "C8"), p(3, "C6"), p(4, "C5")),
        row(2, Trump.NO_TRUMP, p(0, "CK"), p(1, "C7"), p(2, "C10"), p(3, "S9"), p(4, "CQ")),
        row(3, Trump.NO_TRUMP, p(0, "H2"), p(1, "SA"), p(2, "H9"), p(3, "H4"), p(4, "H3"))));
    if (cashed) history.add(
        row(4, Trump.NO_TRUMP, p(1, "CJ"), p(2, "S8"), p(3, "D10"), p(4, "D3"), p(0, "C4")));
    String hand = cashed ? "H6 DQ D4 S3 S4 S5"
        : "CJ " + (returnCard ? "H6 " : "D5 ") + "DA D4 S3 S4 S5";
    var v = view(1, 0, Trump.NO_TRUMP, 17, hand, "", new CardFriend(card("SA")),
        new RevealedFriend(FRIEND), history, List.of());
    var ctx = v.context();
    return new View(v.self(), v.privateInfo(), v.role(), v.contract(), v.friendSelection(),
        new Context(ctx.playOrder(), ctx.declarer(), ctx.friendStatus(), ctx.history(),
            List.of(v.contract()), bidSignal
                ? List.of(new PublicBid(FRIEND, new BidOffer(new Bid(17, Trump.CLUB))))
                : List.of()), List.of());
  }

  private static void withFlag(Runnable body) {
    var old = System.getProperty(FLAG);
    try {
      System.setProperty(FLAG, "true");
      body.run();
    } finally {
      if (old == null) System.clearProperty(FLAG);
      else System.setProperty(FLAG, old);
    }
  }
}
