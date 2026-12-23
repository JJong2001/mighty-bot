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
    System.setProperty(ReturnedSuitRecovery.OPTION,"false");
    var facts = new PlayFacts(v);
    assertTrue(ReturnedSuitRecovery.choose(v,facts,facts.legalActions()).isEmpty());
  }

  @Test void directAceReturnDrawsOutstandingKingAfterMighty() {
    var named = new mighty.game.friend.CardFriend(card("CA"));
    var invite = row(1,NT,p(0,"C7"),p(1,"C3"),p(2,"C4"),p(3,"CA"),p(4,"C2"));
    var v=view(0,0,NT,16,"SA S3 D3 H4 CQ C10 C9 C8 JK","DQ HJ H2",
        named,friend,List.of(invite),List.of(p(3,"CJ"),p(4,"D5")));
    both(v,"SA");
    var ret=row(2,NT,p(3,"CJ"),p(4,"D5"),p(0,"SA"),p(1,"C5"),p(2,"C6"));
    var next=view(0,0,NT,16,"S3 D3 H4 CQ C10 C9 C8 JK","DQ HJ H2",
        named,friend,List.of(invite,ret),List.of());
    var policy=new RulePlayPolicy();
    assertEquals(new JokerLead(Suit.CLUB),policy.choose(next));
    assertEquals(new JokerLead(Suit.CLUB),policy.chooseForContractTrial(next));
    var sweep=row(3,NT,new mighty.game.trick.PublicPlay(new Seat(0),new JokerLead(Suit.CLUB)),
        p(1,"CK"),p(2,"H8"),p(3,"S2"),p(4,"D7"));
    var spent=view(0,0,NT,16,"S3 D3 H4 CQ C10 C9 C8","DQ HJ H2",
        named,friend,List.of(invite,ret,sweep),List.of());
    both(spent,"CQ");
  }

  @Test void controlBeforeConcessionAndPreserveLastEntry() {
    var named=new mighty.game.friend.CardFriend(card("HK"));
    var ally=new RevealedFriend(new Seat(2));
    var a=row(1,NT,p(0,"CA"),p(1,"C8"),p(2,"CJ"),p(3,"C6"),p(4,"C3"));
    var b=row(2,NT,p(0,"H4"),p(1,"HJ"),p(2,"HK"),p(3,"H2"),p(4,"H9"));
    var c=row(3,NT,p(2,"H7"),p(3,"H8"),p(4,"S6"),p(0,"HQ"),p(1,"H6"));
    var d=row(4,NT,p(0,"HA"),p(1,"H10"),p(2,"H3"),p(3,"C7"),p(4,"S7"));
    both(view(0,0,NT,16,"SA SK S9 HA H5 C9 JK","D6 CQ C4",named,ally,List.of(a,b,c),List.of()),"HA");
    both(view(0,0,NT,16,"SA SK S9 H5 C9 JK","D6 CQ C4",named,ally,List.of(a,b,c,d),List.of()),"C9");
    var spent=view(0,0,NT,16,"S8 SK S9 H5 C9 D3","D6 CQ C4",named,ally,List.of(a,b,c,d),List.of());
    var facts=new PlayFacts(spent);
    assertTrue(ControlledMainLoss.choose(spent,facts,facts.legalActions()).isEmpty());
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
