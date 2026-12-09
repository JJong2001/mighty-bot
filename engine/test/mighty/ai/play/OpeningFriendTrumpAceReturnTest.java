package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.action.JokerLead;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.View;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class OpeningFriendTrumpAceReturnTest {
  private static final String HAND = "SA JK CQ D6 D8 D10 DQ H7";

  @Test
  void usesMightyWhenTheOpeningFriendReturnsAfterDrawingWithTrumpAce() {
    var v = afterTrumpAce("DA", false);
    var policy = new RulePlayPolicy();
    assertEquals(card("SA"), policy.choose(v).card());
    var third = row(3, Trump.DIAMOND, p(1, "C7"), p(2, "CK"), p(3, "C8"), p(4, "C9"), p(0, "SA"));
    var next = view(0, 0, Trump.DIAMOND, 16, "JK CQ D6 D8 D10 DQ H7", "S2 H2 H3",
        v.friendSelection(), v.context().friendStatus(),
        List.of(v.context().history().get(0), v.context().history().get(1), third), List.of());
    assertEquals(new JokerLead(Suit.DIAMOND), policy.choose(next));
  }

  @Test
  void doesNotSpendEitherSpecialWhenTheFriendHasASecuredTop() {
    assertEquals(card("CQ"), new RulePlayPolicy().choose(afterTrumpAce("DA", true)).card());
  }

  @Test
  void keepsJokerEvenWhenTheFriendDidNotLeadTrumpAce() {
    assertEquals(card("SA"), new RulePlayPolicy().choose(afterTrumpAce("DK", false)).card());
  }

  @Test
  void usesMightyWhenTheSameReturnArrivesOneTrickLater() {
    var reference = afterTrumpAce("DA", false);
    var third = row(3, Trump.DIAMOND, p(1, "HA"), p(2, "H4"), p(3, "H5"), p(4, "H6"), p(0, "H7"));
    var delayed = view(0, 0, Trump.DIAMOND, 16, "SA JK CQ D6 D8 D10 DQ", "S2 H2 H3",
        reference.friendSelection(), reference.context().friendStatus(),
        List.of(reference.context().history().get(0), reference.context().history().get(1), third),
        reference.trick());
    assertUsesMightyToPreserveJoker(delayed);
  }

  @Test
  void usesMightyOnAnotherSideWhenTheReturnClearsItsOnlyBlocker() {
    var reference = afterTrumpAce("DA", false);
    var third = row(3, Trump.DIAMOND, p(1, "HA"), p(2, "H4"), p(3, "H5"), p(4, "H6"), p(0, "H7"));
    var hearts = view(0, 0, Trump.DIAMOND, 16, "SA JK HQ D6 D8 D10 DQ", "S2 H2 H3",
        reference.friendSelection(), reference.context().friendStatus(),
        List.of(reference.context().history().get(0), reference.context().history().get(1), third),
        List.of(p(1, "H8"), p(2, "HK"), p(3, "H9"), p(4, "H10")));
    assertUsesMightyToPreserveJoker(hearts);
  }

  @Test
  void winsWithAnOrdinaryCardWhenItCanBeatTheOpposition() {
    var reference = afterTrumpAce("DA", false);
    var ordinary = view(0, 0, Trump.DIAMOND, 16, "SA JK CK D6 D8 D10 DQ H7", "S2 H2 H3",
        reference.friendSelection(), reference.context().friendStatus(),
        reference.context().history(),
        List.of(p(1, "C7"), p(2, "CJ"), p(3, "C8"), p(4, "C9")));
    assertEquals(card("CK"), new RulePlayPolicy().choose(ordinary).card());
  }
  private static void assertUsesMightyToPreserveJoker(View view) {
    var decision = new RulePlayPolicy().recommend(view);
    assertEquals(card("SA"), decision.action().card(), decision.reason());
    assertTrue(decision.keepSelectedRank(), decision.reason());
  }
  private static View afterTrumpAce(String secondLead, boolean friendTop) {
    var first = row(1, Trump.DIAMOND, p(0, "C2"), p(1, "CA"), p(2, "C4"), p(3, "C5"), p(4, "C6"));
    var second = row(2, Trump.DIAMOND, p(1, secondLead), p(2, "D2"), p(3, "D3"), p(4, "D4"), p(0, "D5"));
    var third = friendTop
        ? List.of(p(1, "CK"), p(2, "C7"), p(3, "C8"), p(4, "C9"))
        : List.of(p(1, "C7"), p(2, "CK"), p(3, "C8"), p(4, "C9"));
    return view(0, 0, Trump.DIAMOND, 16, HAND, "S2 H2 H3", SpecialFriend.FIRST_TRICK,
        new RevealedFriend(new Seat(1)), List.of(first, second), third);
  }
}

