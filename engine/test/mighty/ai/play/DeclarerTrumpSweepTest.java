package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.List;
import mighty.game.Seat;
import mighty.game.action.JokerLead;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.View;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class DeclarerTrumpSweepTest {
  @Test
  void sweepsWithJokerWhenTheLastHigherTrumpCanBeWithOpposition() {
    assertEquals(new JokerLead(Suit.HEART), new RulePlayPolicy().choose(remainingQueen(false)));
  }

  @Test
  void doesNotSweepWhenOnlyTheFriendCanHoldTheRemainingTrump() {
    var view = remainingQueen(true);
    assertEquals(
        java.util.Set.of(new Seat(1)),
        new PlayFacts(view).locations().possibleHolders(card("HQ")));
    assertNotEquals(new JokerLead(Suit.HEART), new RulePlayPolicy().choose(view));
  }

  private static View remainingQueen(boolean oppositionVoid) {
    var trump = Trump.HEART;
    return view(
        2,
        2,
        trump,
        16,
        "H10 CJ JK C2 H9 C3",
        oppositionVoid ? "S10 H7 D10" : "S10 D8 D10",
        SpecialFriend.FIRST_TRICK,
        new RevealedFriend(new Seat(1)),
        List.of(
            row(1, trump, p(2, "S2"), p(3, "S9"), p(4, "S4"), p(0, "S6"), p(1, "SK")),
            row(2, trump, p(1, "HK"), p(2, "H8"), p(3, "H2"), p(4, "H4"), p(0, "H5")),
            row(3, trump, p(1, "HJ"), p(2, "SA"), p(3, "H3"), p(4, "D6"), p(0, "D5")),
            row(
                4, trump, p(2, "HA"), p(3, oppositionVoid ? "D8" : "H7"),
                p(4, "C5"), p(0, "D7"), p(1, "H6"))),
        List.of());
  }
}
