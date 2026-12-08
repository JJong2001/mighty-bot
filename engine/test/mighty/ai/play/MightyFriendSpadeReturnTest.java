package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.friend.CardFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.View;
import mighty.model.Joker;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class MightyFriendSpadeReturnTest {
  @Test
  void keepsJokerWhenTheLikelyMightyFriendReturnsSpadeKing() {
    var view = turn("SQ JK D9 D10 DJ DQ DK HA C8", "SA");
    var facts = new PlayFacts(view);
    assertTrue(facts.teams().isLikelyAlly(new Seat(1)));
    assertFalse(facts.teams().isAlly(new Seat(1)));
    assertTrue(facts.locations().possibleHolders(card("SA")).contains(new Seat(1)));
    assertEquals(card("SQ"), new RulePlayPolicy().choose(view).card());
  }

  @Test
  void stillFollowsLowWhenThereIsNoPointToProtect() {
    var view = turn("S2 JK D9 D10 DJ DQ DK HA C8", "SA");
    assertEquals(card("S2"), new RulePlayPolicy().choose(view).card());
  }

  @Test
  void preservesTheExistingPointProtectionForADifferentFriendCard() {
    var view = turn("SQ JK D9 D10 DJ DQ DK HA C8", "CA");
    assertEquals(Joker.INSTANCE, new RulePlayPolicy().choose(view).card());
  }

  private static View turn(String hand, String friend) {
    var first = row(1, Trump.NO_TRUMP, p(0, "D2"), p(1, "DA"), p(2, "D3"), p(3, "D4"), p(4, "D5"));
    return view(0, 0, Trump.NO_TRUMP, 16, hand, "C2 C3 H2", new CardFriend(card(friend)),
        UnrevealedFriend.INSTANCE, List.of(first),
        List.of(p(1, "SK"), p(2, "S3"), p(3, "S4"), p(4, "S5")));
  }
}
