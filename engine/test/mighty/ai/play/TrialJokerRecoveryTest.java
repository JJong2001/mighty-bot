package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class TrialJokerRecoveryTest {
  @Test void cheapTrialCanPreserveJokerOnSecuredOrdinaryRecoveryButNotUnsecuredRecovery() {
    var key = RulePlayPolicy.TRIAL_JOKER_RECOVERY;
    var saved = System.getProperty(key);
    try {
      var policy = new RulePlayPolicy();
      var secured = returned("HK");
      System.setProperty(key, "false");
      assertEquals(card("JK"), policy.chooseForContractTrial(secured).card());
      System.setProperty(key, "true");
      assertEquals(card("HK"), policy.chooseForContractTrial(secured).card());
      assertEquals(card("HK"), policy.choose(secured).card());
      assertEquals(card("JK"), policy.chooseForContractTrial(returned("H7")).card());
    } finally {
      if (saved == null) System.clearProperty(key);
      else System.setProperty(key, saved);
    }
  }

  private static mighty.game.observation.View returned(String cover) {
    var nt = Trump.NO_TRUMP;
    var first = row(1, nt, p(0,"H5"), p(1,"HQ"), p(2,"H3"), p(3,"H8"), p(4,"HA"));
    return view(0, 0, nt, 16, "SA DA " + cover + " CQ CJ C10 C8 C4 JK", "D8 H4 SJ",
        new CardFriend(card("HA")), new RevealedFriend(new Seat(4)), List.of(first),
        List.of(p(4,"H10")));
  }
}
