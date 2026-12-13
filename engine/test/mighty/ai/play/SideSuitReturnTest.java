package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import mighty.game.Seat;
import mighty.game.friend.*;
import mighty.game.trick.PublicTrick;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class SideSuitReturnTest {
  private static final Trump TRUMP = Trump.HEART;
  private static final CardFriend FRIEND = new CardFriend(Joker.INSTANCE);

  private List<PublicTrick> cleared() {
    return new ArrayList<>(List.of(
        row(1, TRUMP, p(0, "HA"), p(1, "H2"), p(2, "H3"), p(3, "H4"), p(4, "H5")),
        row(2, TRUMP, p(0, "HK"), p(1, "H6"), p(2, "H7"), p(3, "H8"), p(4, "H9")),
        row(3, TRUMP, p(0, "HQ"), p(1, "HJ"), p(2, "H10"), p(3, "S2"), p(4, "S3"))));
  }

  @Test
  void asksJokerOnDevelopableSuitEvenWithNoOwnTrumpLeft() {
    var v = view(0, 0, TRUMP, 17, "CK C7 C6 D2 S4 S5 SA", "S6 S7 S8",
        FRIEND, UnrevealedFriend.INSTANCE, cleared(), List.of());
    var result = new RulePlayPolicy().recommend(v);
    assertEquals(card("C6"), result.action().card(), result::reason);
  }

  @Test
  void returnsTheRequestedSuitAfterCashingASideAce() {
    var h = cleared();
    h.add(row(4, TRUMP, p(0, "C6"), p(1, "C3"), p(2, "C4"), p(3, "C5"), p(4, "JK")));
    var friend = new RevealedFriend(new Seat(4));
    var policy = new RulePlayPolicy();
    var first = view(4, 0, TRUMP, 17, "C9 C8 DA D8 DQ S9", "", FRIEND, friend, h, List.of());
    assertEquals(card("DA"), policy.choose(first).card());
    h.add(row(5, TRUMP, p(4, "DA"), p(0, "D2"), p(1, "D3"), p(2, "D4"), p(3, "D5")));
    var next = view(4, 0, TRUMP, 17, "C9 C8 D8 DQ S9", "", FRIEND, friend, h, List.of());
    assertEquals(card("C9"), policy.choose(next).card());
  }

  @Test
  void returnsCalledSuitAfterMightySpent() {
    var h = cleared();
    h.add(row(4, TRUMP, p(0, "SA"), p(1, "S9"), p(2, "S10"), p(3, "SJ"), p(4, "SQ")));
    h.add(row(5, TRUMP, p(0, "C6"), p(1, "C3"), p(2, "C4"), p(3, "C5"), p(4, "JK")));
    var v = view(4, 0, TRUMP, 17, "C9 C8 D2 D8 DQ", "",
        FRIEND, new RevealedFriend(new Seat(4)), h, List.of());
    var result = new RulePlayPolicy().recommend(v);
    assertEquals(card("C9"), result.action().card(), result::reason);
  }
}
