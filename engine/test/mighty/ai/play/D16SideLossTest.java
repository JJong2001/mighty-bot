package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.action.JokerLead;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class D16SideLossTest {
  @Test void lightPolicyTakesSecuredOrdinaryFriendReturnAndRetainsJoker() {
    var nt=Trump.NO_TRUMP;
    var prefix=List.of(
        row(1,nt,p(0,"HA"),p(1,"H7"),p(2,"H8"),p(3,"H3"),p(4,"H5")),
        row(2,nt,p(0,"C2"),p(1,"C8"),p(2,"CA"),p(3,"C5"),p(4,"C4")),
        row(3,nt,p(2,"CQ"),p(3,"C9"),p(4,"D6"),p(0,"C3"),p(1,"D5")),
        row(4,nt,p(2,"CJ"),p(3,"S5"),p(4,"D7"),p(0,"C6"),p(1,"H9")));
    var now=List.of(p(2,"C10"),p(3,"S9"),p(4,"DQ"));
    var secured=view(0,0,nt,16,"CK H6 H4 SA JK S4","DK DJ SJ",
        new CardFriend(card("CA")),new RevealedFriend(new Seat(2)),prefix,now);
    var insecure=view(0,0,nt,16,"C7 H6 H4 SA JK S4","DK DJ SJ",
        new CardFriend(card("CA")),new RevealedFriend(new Seat(2)),prefix,now);
    var key=NoTrumpSideLoss.OPTION;
    var saved=System.getProperty(key);
    try {
      var policy=new RulePlayPolicy();
      System.setProperty(key,"false");
      assertEquals(card("JK"),policy.chooseForContractTrial(secured).card());
      var insecureBaseline=policy.chooseForContractTrial(insecure);
      System.setProperty(key,"true");
      assertEquals(card("CK"),policy.chooseForContractTrial(secured).card());
      assertEquals(card("CK"),policy.choose(secured).card());
      assertEquals(insecureBaseline,policy.chooseForContractTrial(insecure));
    } finally {
      if(saved==null)System.clearProperty(key);else System.setProperty(key,saved);
    }
  }

  @Test void preservesImmediateJokerPromotionRatherThanTakingAnEarlierLoss() {
    var nt=Trump.NO_TRUMP;
    var prefix=List.of(
        row(1,nt,p(0,"HA"),p(1,"H2"),p(2,"H5"),p(3,"HQ"),p(4,"S10")),
        row(2,nt,p(0,"C2"),p(1,"CQ"),p(2,"C4"),p(3,"C9"),p(4,"CA")),
        row(3,nt,p(4,"C8"),p(0,"CK"),p(1,"D3"),p(2,"C10"),p(3,"CJ")));
    var v=view(0,0,nt,16,"H6 H4 C3 C6 SA JK S4","DK DJ SJ",new CardFriend(card("CA")),
        new RevealedFriend(new Seat(4)),prefix,List.of());
    var baseline=new PlayDecision(new JokerLead(Suit.CLUB),"activate own run",true);
    var facts = new PlayFacts(v);
    var key=NoTrumpSideLoss.OPTION;
    var saved=System.getProperty(key);
    try {
      System.setProperty(key,"true");
      assertEquals(baseline,NoTrumpSideLoss.prefer(v,facts,facts.legalActions(),baseline));
    } finally {
      if(saved==null)System.clearProperty(key);else System.setProperty(key,saved);
    }
  }

  @Test void canRetainBothControlsButDoesNotConcedeAtFullNoTrump() {
    var nt=Trump.NO_TRUMP;
    var prefix=List.of(
        row(1,nt,p(0,"HA"),p(1,"H7"),p(2,"H8"),p(3,"H3"),p(4,"H5")),
        row(2,nt,p(0,"C2"),p(1,"C8"),p(2,"CA"),p(3,"C5"),p(4,"C4")),
        row(3,nt,p(2,"CQ"),p(3,"C9"),p(4,"D6"),p(0,"C3"),p(1,"D5")),
        row(4,nt,p(2,"CJ"),p(3,"S5"),p(4,"D7"),p(0,"C6"),p(1,"H9")),
        row(5,nt,p(2,"C10"),p(3,"S9"),p(4,"DQ"),p(0,"CK"),p(1,"S3")));
    var ordinary=view(0,0,nt,16,"H6 H4 SA JK S4","DK DJ SJ",new CardFriend(card("CA")),
        new RevealedFriend(new Seat(2)),prefix,List.of());
    var full=view(0,0,nt,20,"H6 H4 SA JK S4","DK DJ SJ",new CardFriend(card("CA")),
        new RevealedFriend(new Seat(2)),prefix,List.of());
    var baseline=new PlayDecision(new JokerLead(Suit.CLUB),"control",true);
    var key=NoTrumpSideLoss.OPTION;
    var saved=System.getProperty(key);
    try {
      System.setProperty(key,"false");
      var facts=new PlayFacts(ordinary);
      assertEquals(baseline,NoTrumpSideLoss.prefer(ordinary,facts,facts.legalActions(),baseline));
      System.setProperty(key,"true");
      assertEquals(card("H4"),NoTrumpSideLoss.prefer(ordinary,facts,facts.legalActions(),baseline).action().card());
      var fullFacts=new PlayFacts(full);
      assertEquals(baseline,NoTrumpSideLoss.prefer(full,fullFacts,fullFacts.legalActions(),baseline));
    } finally {
      if(saved==null)System.clearProperty(key);else System.setProperty(key,saved);
    }
  }
}
