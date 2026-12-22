package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.Seat;
import mighty.game.action.StandardPlay;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.game.trick.PublicTrick;
import mighty.model.Trump;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.parallel.*;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class SideReturnTest {
  private final Map<String,String> prior = new HashMap<>();
  private static final String LOW = "mighty.experimental.lowSideReturn";
  private static final Trump NT = Trump.NO_TRUMP;
  private final List<PublicTrick> history = List.of(
      row(1,NT,p(0,"HA"),p(1,"H6"),p(2,"H10"),p(3,"H3"),p(4,"H9")),
      row(2,NT,p(0,"D2"),p(1,"D3"),p(2,"DJ"),p(3,"D6"),p(4,"DA")),
      row(3,NT,p(4,"D4"),p(0,"SA"),p(1,"DQ"),p(2,"D7"),p(3,"D8")),
      row(4,NT,p(0,"DK"),p(1,"S7"),p(2,"D9"),p(3,"H8"),p(4,"C10")),
      row(5,NT,p(0,"C3"),p(1,"C6"),p(2,"C2"),p(3,"C8"),p(4,"CJ")));

  @BeforeEach void enable() {
    for(var k:List.of(LOW,ReturnedSuitRecovery.SIDE,JokerCoveredLoss.LEAD,JokerCoveredLoss.SHED))
      prior.put(k,System.setProperty(k,"true"));
  }
  @AfterEach void restore() {
    prior.forEach((k,v)->{if(v==null)System.clearProperty(k);else System.setProperty(k,v);});
  }
  private View position(int self,int points,String hand,int completed,String led) {
    return view(self,0,NT,points,hand,self==0?"C4 CQ H2":"",
        new CardFriend(card("DA")),new RevealedFriend(new Seat(4)),history.subList(0,completed),
        led==null?List.of():List.of(p(4,led)));
  }
  private void both(View v,String code) {
    var policy=new RulePlayPolicy();
    for(var a:List.of(policy.choose(v),policy.chooseForContractTrial(v))) {
      assertEquals(card(code),a.card());
      assertFalse(((StandardPlay)a).call());
    }
  }
  @Test void cashAndInvite() {
    both(position(0,16,"SA SK S9 DK D10 D5 C3 JK",2,"D4"),"SA");
    both(position(0,16,"SK S9 DK D10 D5 C3 JK",3,null),"DK");
    both(position(0,16,"SK S9 D10 D5 C3 JK",4,null),"C3");
  }
  @Test void protectPointAndShed() {
    both(position(4,16,"H4 H5 H7 HJ S3",5,null),"H4");
    both(position(0,16,"SK S9 D10 D5 JK",5,"H4"),"S9");
  }
  @Test void keepWinningKing() {
    both(position(4,16,"H4 H5 H7 HK S3",5,null),"HK");
  }
  @Test void avoidUnsafeLoss() {
    for(var v:List.of(position(0,18,"SK S9 D10 D5 JK",5,"H4"),
        position(0,16,"SK S9 D10 D5 JK",5,"HJ"),
        position(0,16,"SK S9 D10 D5 JK",5,"S3"),
        position(0,17,"SK S9 D10 D5 C3 JK",4,null))) {
      var f=new PlayFacts(v);
      assertTrue(JokerCoveredLoss.choose(v,f,f.legalActions()).isEmpty());
    }
  }
}
