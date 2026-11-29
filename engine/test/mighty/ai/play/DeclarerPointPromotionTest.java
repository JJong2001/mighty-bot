package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.PublicBid;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.Context;
import mighty.game.observation.View;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class DeclarerPointPromotionTest {
  private static final Trump TRUMP = Trump.DIAMOND;
  private static final String HAND = "SJ SA S3 D7 D9 S7 D4 D10";
  private static final String BURIED = "C7 H7 C2";
  private static final Bid AWARD = new Bid(15, Trump.NO_TRUMP);

  private static View game62(String hand, String buried) {
    var position =
        view(0, 0, TRUMP, 17, hand, buried, new CardFriend(card("JK")),
            new RevealedFriend(new Seat(1)),
            List.of(
                row(1, TRUMP, p(0, "SK"), p(1, "S9"), p(2, "S10"), p(3, "S5"), p(4, "S2")),
                row(2, TRUMP, p(0, "DJ"), p(1, "JK"), p(2, "DA"), p(3, "D6"), p(4, "D2"))),
            List.of(p(1, "CA"), p(2, "C6"), p(3, "C8"), p(4, "C10")));
    var c = position.context();
    var auction = List.of(
        new PublicBid(new Seat(4), new BidOffer(new Bid(13, TRUMP))),
        new PublicBid(new Seat(0), new BidOffer(AWARD)),
        new PublicBid(new Seat(1), BidPass.INSTANCE),
        new PublicBid(new Seat(2), BidPass.INSTANCE),
        new PublicBid(new Seat(3), BidPass.INSTANCE),
        new PublicBid(new Seat(4), BidPass.INSTANCE));
    return new View(position.self(), position.privateInfo(), position.role(), position.contract(),
        position.friendSelection(), new Context(c.playOrder(), c.declarer(), c.friendStatus(),
            c.history(), List.of(AWARD, position.contract()), auction), position.trick());
  }

  @Test
  void game62FeedsJackWhenQueenCanDuckTheDevelopmentLeads() {
    var view = game62(HAND, BURIED);
    assertEquals(card("SJ"), new RulePlayPolicy().choose(view).card());
  }

  @Test
  void keepsJackWithOneBlockerAndTwoReentries() {
    var view = game62(HAND.replace("D10", "DK"), "S4 S6 S8");
    assertEquals(0, new RulePlayPolicy().choose(view).card().points());
  }

  @Test
  void decisivePointCanSpendEvenAnAlreadyPromotedJack() {
    var view =
        view(0, 0, TRUMP, 13, "SJ SA S3 D9 S7 D4", BURIED, new CardFriend(card("JK")),
            new RevealedFriend(new Seat(1)),
            List.of(
                row(1, TRUMP, p(0, "SK"), p(1, "S9"), p(2, "S10"), p(3, "SQ"), p(4, "S2")),
                row(2, TRUMP, p(0, "DJ"), p(1, "JK"), p(2, "DA"), p(3, "D6"), p(4, "D2")),
                row(3, TRUMP, p(1, "HA"), p(2, "HK"), p(3, "HQ"), p(4, "HJ"), p(0, "H2")),
                row(4, TRUMP, p(1, "DK"), p(2, "DQ"), p(3, "D8"), p(4, "D3"), p(0, "D7"))),
            List.of(p(1, "CA"), p(2, "C6"), p(3, "C8"), p(4, "C9")));
    var facts = new PlayFacts(view);
    assertTrue(facts.isSuitTop(card("SJ")));
    assertEquals(card("SJ"), ScoreSupport.decisive(view, facts, facts.legalActions()).orElseThrow().card());
    assertEquals(card("SJ"), new RulePlayPolicy().choose(view).card());
  }

  @Test
  void feedsJackWhenTheExternalQueenCannotBeForcedOutWithOneProbe() {
    var view = game62(HAND.replace("S3", "D5"), BURIED);
    assertEquals(card("SJ"), new RulePlayPolicy().choose(view).card());
  }
}

