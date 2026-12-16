package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.View;
import mighty.game.trick.PublicPlay;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class FriendTenReturnTest {
  private static View afterOpening(int declarer, int friend, String trumps, boolean jokerGone) {
    var plays = new PublicPlay[5];
    for (int i = 0; i < 5; i++) {
      int seat = (declarer + i) % 5;
      plays[i] = p(seat, seat == friend ? "CA" : jokerGone && i == 1 ? "JK" : "C" + (i + 2));
    }
    return view(friend, declarer, Trump.DIAMOND, 17, trumps + " H4 H7 H9 S4 S7 S9 C8",
        "", SpecialFriend.FIRST_TRICK, new RevealedFriend(new Seat(friend)),
        List.of(row(1, Trump.DIAMOND, plays)), List.of());
  }

  private static void check(View view, String expected) {
    var policy = new RulePlayPolicy();
    assertEquals(card(expected), policy.choose(view).card());
    assertEquals(card(expected), policy.chooseForContractTrial(view).card());
  }

  @Test void lowReturnWhenTwoOrThreeOpponentsActAfterDeclarer() {
    check(afterOpening(0, 4, "D10 D3", false), "D3");
    check(afterOpening(0, 3, "D10 D3", false), "D3");
    check(afterOpening(2, 1, "D10 D3", false), "D3");
  }

  @Test void keepTheTenWhenDeclarerActsLate() {
    check(afterOpening(0, 1, "D10 D3", false), "D10");
    check(afterOpening(0, 2, "D10 D3", false), "D10");
  }

  @Test void keepNormalReturnsWithoutTheThreatOrAnAlternative() {
    check(afterOpening(0, 4, "D10 D3", true), "D10");
    check(afterOpening(0, 3, "D10 S5", false), "D10");
    check(afterOpening(0, 4, "DA D3", false), "DA");
  }
}
