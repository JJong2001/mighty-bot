package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.Seat;
import mighty.game.action.JokerLead;
import mighty.game.friend.*;
import mighty.game.trick.PublicPlay;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class RunAndSupportTest {
  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test
  void drawsLastSpadeThenCashesBothSmallSpadesBeforeConceding() {
    var nt = Trump.NO_TRUMP;
    var h=List.of(row(1,nt,p(0,"HA"),p(1,"H2"),p(2,"H3"),p(3,"H4"),p(4,"H5")),
        row(2,nt,p(0,"CA"),p(1,"C2"),p(2,"C4"),p(3,"C5"),p(4,"C6")),
        row(3,nt,p(0,"SK"),p(1,"S3"),p(2,"S4"),p(3,"S5"),p(4,"S6")),
        row(4,nt,p(0,"SQ"),p(1,"S8"),p(2,"S9"),p(3,"SJ"),p(4,"D2")),
        row(5,nt,p(0,"DA"),p(1,"D3"),p(2,"D4"),p(3,"D5"),p(4,"D6")),
        row(6,nt,new PublicPlay(new Seat(0),new JokerLead(Suit.CLUB)),p(1,"C7"),p(2,"C8"),p(3,"C9"),p(4,"C10")));
    var history = new ArrayList<>(h);
    for (String held : List.of("SA S7 S2 D7", "S7 S2 D7", "S2 D7")) {
      var v = view(0, 0, nt, 17, held, "H6 H7 H8", SpecialFriend.NONE,
          NoFriend.INSTANCE, history, List.of());
      var expected = card(held.split(" ")[0]);
      assertEquals(expected, policy.choose(v).card());
      assertEquals(expected, policy.chooseForContractTrial(v).card());
      if (history.size() == 6)
        history.add(row(7, nt, p(0,"SA"), p(1,"S10"), p(2,"D8"), p(3,"D9"), p(4,"H9")));
      else if (history.size() == 7)
        history.add(row(8, nt, p(0,"S7"), p(1,"HJ"), p(2,"HQ"), p(3,"HK"), p(4,"H10")));
    }
  }

  @Test
  void teammateCanOvertakeWithoutLosingThePoint() {
    for (var trump : List.of(Trump.NO_TRUMP, Trump.SPADE)) {
      var v = view(2, 0, trump, 15, "CK HK SQ SJ C4 C5 H6 H7 H8 H9", "",
          SpecialFriend.NONE, NoFriend.INSTANCE, List.of(), List.of(p(0,"D2"), p(1,"DK")));
      var facts = new PlayFacts(v, true);
      assertFalse(facts.isSecured(facts.currentWinner().orElseThrow()));
      assertTrue(facts.isAllyTrickSecured());
      assertEquals(1, policy.choose(v).card().points());
      assertEquals(1, policy.chooseForContractTrial(v).card().points());
    }
  }

  @Test
  void possibleOvertakeByFriendIsNotSecure() {
    var v = view(2, 0, Trump.NO_TRUMP, 15, "CK HK SQ SJ C4 C5 H6 H7 H8 H9", "",
        new CardFriend(card("DA")), UnrevealedFriend.INSTANCE, List.of(),
        List.of(p(0,"D2"), p(1,"DK")));
    assertFalse(new PlayFacts(v, true).isAllyTrickSecured());
  }
}
