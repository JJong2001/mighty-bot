package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.Context;
import mighty.game.observation.View;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.game.friend.UnrevealedFriend;
import mighty.model.Joker;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class FriendControlPlanTest {
  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test
  void winsWithTrumpAceAndReturnsLowButStillCoversJoker() {
    var tr = Trump.CLUB;
    var first = row(1, tr, p(0,"HA"), p(1,"H2"), p(2,"H3"), p(3,"H4"), p(4,"H5"));
    var friend = new CardFriend(card("SA"));
    for (String opposing : List.of("CK", "JK", "C7")) {
      var v = view(4, 0, tr, 17, "CA C3 SA D4 DJ H6 S6 S8 S9", "", friend,
          UnrevealedFriend.INSTANCE, List.of(first),
          List.of(p(0,"C9"), p(1,"C4"), p(2,opposing), p(3,"C5")));
      var expected = card(opposing.equals("JK") ? "SA" : opposing.equals("CK") ? "CA" : "C3");
      assertEquals(expected, policy.choose(v).card());
      assertEquals(expected, policy.chooseForContractTrial(v).card());
    }
    var second = row(2, tr, p(0,"C9"), p(1,"C4"), p(2,"CK"), p(3,"C5"), p(4,"CA"));
    var back = view(4, 0, tr, 17, "C3 SA D4 DJ H6 S6 S8 S9", "", friend,
        UnrevealedFriend.INSTANCE, List.of(first, second), List.of());
    assertEquals(card("C3"), policy.choose(back).card());
    assertEquals(card("C3"), policy.chooseForContractTrial(back).card());
  }

  @Test
  void clubHonorFriendDiscardsJokerBeforeCallButNotWhenHoldingCallCard() {
    for (String target : List.of("CA", "CK")) {
      for (String other : List.of("C4", "C3")) {
        var v = view(1, 0, Trump.NO_TRUMP, 17, target + " " + other + " S4 JK D2 D4 H2 H6 S6 S8",
            "", new CardFriend(card(target)), UnrevealedFriend.INSTANCE, List.of(), List.of(p(0,"HA")));
        assertEquals(other.equals("C4"), policy.choose(v).card() == Joker.INSTANCE);
        assertEquals(other.equals("C4"), policy.chooseForContractTrial(v).card() == Joker.INSTANCE);
      }
    }
  }

  @Test
  void fullNoTrumpAvoidsShownVoidButHonorsAnnouncedReturn() {
    var nt = Trump.NO_TRUMP;
    var first = row(1, nt, p(0,"C5"), p(1,"SA"), p(2,"CJ"), p(3,"C4"), p(4,"C8"));
    var second = row(2, nt, p(1,"CA"), p(2,"H4"), p(3,"C6"), p(4,"C7"), p(0,"S3"));
    var v = view(1, 0, nt, 20, "D6 D3 H5 HQ D10 DJ C2 HJ", "",
        new CardFriend(card("SA")), new RevealedFriend(new Seat(1)), List.of(first, second), List.of());
    var original = new Bid(16, Trump.SPADE);
    for (boolean marked : List.of(false, true)) {
      var bids = marked ? List.of(original, new Bid(20, Trump.HEART), v.contract())
                        : List.of(original, v.contract());
      var c = v.context();
      var current = new View(v.self(), v.privateInfo(), v.role(), v.contract(), v.friendSelection(),
          new Context(c.playOrder(), c.declarer(), c.friendStatus(), c.history(), bids), v.trick());
      for (var a : List.of(policy.choose(current), policy.chooseForContractTrial(current))) {
        var suit = ((StandardCard) a.card()).suit();
        if (marked) assertEquals(Suit.HEART, suit);
        else assertTrue(suit == Suit.HEART || suit == Suit.DIAMOND);
      }
    }
  }
}
