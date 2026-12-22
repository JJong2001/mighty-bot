package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.action.JokerLead;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.View;
import mighty.model.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.parallel.*;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class ReturnedSuitRecoveryTest {
  private static final Trump NT = Trump.NO_TRUMP;
  private final String prior = System.getProperty(ReturnedSuitRecovery.OPTION);
  @BeforeEach void enable() { System.setProperty(ReturnedSuitRecovery.OPTION, "true"); }
  @AfterEach void restore() {
    if (prior == null) System.clearProperty(ReturnedSuitRecovery.OPTION);
    else System.setProperty(ReturnedSuitRecovery.OPTION, prior);
  }

  private final mighty.game.trick.PublicTrick first = row(1, NT,
      p(0,"D3"),p(1,"DQ"),p(2,"D4"),p(3,"DK"),p(4,"D10"));
  private final mighty.game.trick.PublicTrick side = row(2, NT,
      p(3,"HA"),p(4,"H9"),p(0,"H7"),p(1,"H8"),p(2,"H3"));
  private final mighty.game.trick.PublicTrick recovery = row(3, NT,
      p(3,"D8"),p(4,"S7"),p(0,"SA"),p(1,"S2"),p(2,"D7"));
  private final RevealedFriend friend = new RevealedFriend(new Seat(3));

  private static void both(View v, String code) {
    var policy = new RulePlayPolicy();
    assertEquals(card(code), policy.choose(v).card());
    assertEquals(card(code), policy.chooseForContractTrial(v).card());
  }

  @Test void returnAfterExtraWinnerKeepsAce() {
    var v=view(0,0,NT,16,"SA SK SQ S6 DA D6 D5 JK","H5 H6 CQ",
        SpecialFriend.FIRST_TRICK,friend,List.of(first,side),List.of(p(3,"D8"),p(4,"S7")));
    both(v,"SA");
    var cash=view(0,0,NT,16,"SK SQ S6 DA D6 D5 JK","H5 H6 CQ",
        SpecialFriend.FIRST_TRICK,friend,List.of(first,side,recovery),List.of());
    both(cash,"DA");
    System.clearProperty(ReturnedSuitRecovery.OPTION);
    var facts = new PlayFacts(v);
    assertTrue(ReturnedSuitRecovery.choose(v,facts,facts.legalActions()).isEmpty());
  }

  @Test void rechecksBlockersAfterAce() {
    for (boolean blocked : List.of(false,true)) {
      var ace=row(4,NT,p(0,"DA"),p(1,"C6"),p(2,blocked?"D9":"DJ"),p(3,"D2"),p(4,"S8"));
      var v=view(0,0,NT,16,blocked?"SK SQ S6 D6 D5 JK":"SK SQ S6 D9 D6 JK","H5 H6 CQ",
          SpecialFriend.FIRST_TRICK,friend,List.of(first,side,recovery,ace),List.of());
      if (blocked) {
        var policy=new RulePlayPolicy();
        assertEquals(new JokerLead(Suit.DIAMOND),policy.choose(v));
        assertEquals(new JokerLead(Suit.DIAMOND),policy.chooseForContractTrial(v));
      } else both(v,"D9");
    }
  }

  @Test void differentReturnOrAbsentJokerDoesNotTrigger() {
    for (var missing : List.of(false,true)) {
      var v=view(0,0,NT,16,missing?"SA SK SQ S6 DA D6 D5 C4":"SA SK SQ S6 DA D6 D5 JK",
          "H5 H6 CQ",SpecialFriend.FIRST_TRICK,friend,List.of(first,side),
          missing?List.of(p(3,"D8"),p(4,"S7")):List.of(p(3,"C8"),p(4,"C9")));
      var facts=new PlayFacts(v);
      assertTrue(ReturnedSuitRecovery.choose(v,facts,facts.legalActions()).isEmpty());
    }
  }
}
