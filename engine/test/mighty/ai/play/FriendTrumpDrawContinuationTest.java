package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.View;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class FriendTrumpDrawContinuationTest {
  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test void keepsReturningHighTrumpOverAnUnsecuredSideAceWhileJokerRemains() {
    var position = afterTrumpRecovery(false);
    assertEquals(card("D10"), policy.choose(position).card());
    assertEquals(card("D10"), policy.chooseForContractTrial(position).card());
  }

  @Test void preservesTheOrdinarySideCashOnceJokerIsPubliclySpent() {
    assertEquals(card("CA"), policy.choose(afterTrumpRecovery(true)).card());
  }

  private static View afterTrumpRecovery(boolean jokerSpent) {
    var trump = Trump.DIAMOND;
    var first = row(1, trump, p(0,"SA"), p(1, jokerSpent ? "JK" : "S2"), p(2,"S3"),
        p(3,"S4"), p(4,"S5"));
    var second = row(2, trump, p(0,"DA"), p(1,"D7"), p(2,"D8"), p(3,"D9"), p(4,"DJ"));
    var third = row(3, trump, p(0,"D2"), p(1,"D3"), p(2,"DK"), p(3,"C3"), p(4,"C4"));
    return view(2, 0, trump, 17, "D10 D6 CA C8 S8 H8 H7", "", new CardFriend(card("DK")),
        new RevealedFriend(new Seat(2)), List.of(first, second, third), List.of());
  }
}
