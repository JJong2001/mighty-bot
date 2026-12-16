package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.friend.*;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class OpeningPressureSignalTest {

  @Test
  void pressureWithHighConnectionOnlyUntilMightyAppears() {
    var policy = new RulePlayPolicy();
    var friend = new CardFriend(card("SA"));
    var hand = "CK CQ C5 S2 S3 S4 H2 H3 D4 D5";
    var before = view(1, 0, Trump.HEART, 17, hand, "", friend, UnrevealedFriend.INSTANCE, List.of(),
        List.of(p(0, "C10")));
    var after = view(2, 0, Trump.HEART, 17, hand, "", friend,
        new RevealedFriend(new mighty.game.Seat(1)), List.of(), List.of(p(0, "C10"), p(1, "SA")));
    assertEquals(card("CK"), policy.choose(before).card());
    assertEquals(card("CK"), policy.chooseForContractTrial(before).card());
    assertEquals(card("C5"), policy.choose(after).card());
    assertEquals(card("C5"), policy.chooseForContractTrial(after).card());
  }
}
