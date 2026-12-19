package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class SideRecoveryTest {
  @Test
  void takeFreeLeadThenConcedeBeforeSpendingRecovery() {
    var tr = Trump.DIAMOND;
    var first = row(1, tr, p(0,"C2"), p(1,"CA"), p(2,"CK"), p(3,"C6"), p(4,"C7"));
    var friend = new CardFriend(card("CK"));
    var status = new RevealedFriend(new Seat(2));
    var policy = new RulePlayPolicy();
    var last = view(0, 0, tr, 17, "H6 HK DA DK DQ D8 D6 JK SA", "C9 CJ S3",
        friend, status, List.of(first), List.of(p(1,"HQ"),p(2,"H2"),p(3,"H3"),p(4,"H4")));
    assertEquals(card("HK"), policy.choose(last).card());
    var second = row(2, tr, p(1,"HQ"), p(2,"H2"), p(3,"H3"), p(4,"H4"), p(0,"HK"));
    for (int points : List.of(17, 18, 20)) {
      var next = view(0, 0, tr, points, "H6 DA DK DQ D8 D6 JK SA", "C9 CJ S3",
          friend, status, List.of(first, second), List.of());
      var selectedPlay = policy.choose(next);
      assertEquals(points == 17, selectedPlay.card().equals(card("H6")));
      assertEquals(selectedPlay, policy.chooseForContractTrial(next));
    }
  }
}
