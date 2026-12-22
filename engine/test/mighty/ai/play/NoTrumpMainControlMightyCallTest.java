package mighty.ai.play;
import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import mighty.game.action.JokerLead;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.trick.PublicTrick;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class NoTrumpMainControlMightyCallTest {
  static final Trump NT=Trump.NO_TRUMP;
  static final List<String> HANDS=List.of(
      "HA HK HQ H9 H7 H4 H3 DT D5 JK",
      "H8 SA D3 D6 C7 CQ SJ H6 D9 ST",
      "H5 CJ S6 C6 C4 DA S7 C2 SQ D7",
      "C5 HJ SK H2 DK DQ S8 C9 CK D8",
      "C8 CA S9 HT C3 D4 DJ S3 S4 CT");
  static final Bid AWARD=new Bid(15,Trump.DIAMOND), B=new Bid(17,NT);
  static final CardFriend M=new CardFriend(card("SA"));
  static final String MUD="S5 S2 D2";
  static final PublicTrick ONE=row(1,NT,p(0,"HA"),p(1,"H8"),p(2,"H5"),p(3,"H2"),p(4,"HT"));
  static final PublicTrick TWO=row(2,NT,p(0,"HK"),p(1,"H6"),p(2,"S7"),p(3,"HJ"),p(4,"C8"));
  static final PublicTrick THREE=row(3,NT,p(0,"DT"),p(1,"SA"),p(2,"D7"),p(3,"D8"),p(4,"D4"));
  static final PublicTrick FOUR=row(4,NT,p(1,"D9"),p(2,"DA"),p(3,"DQ"),p(4,"DJ"),p(0,"JK"));
  static final String R=NoTrumpMainControlMightyCall.OPTION,OLD=NoTrumpMainFirstMightyCall.OPTION;
  static void with(boolean revised,boolean old,Runnable r){
    var a=System.getProperty(R);var b=System.getProperty(OLD);
    try{System.setProperty(R,""+revised);System.setProperty(OLD,""+old);r.run();}
    finally{if(a==null)System.clearProperty(R);else System.setProperty(R,a);
      if(b==null)System.clearProperty(OLD);else System.setProperty(OLD,b);}
  }
  static void expect(mighty.game.observation.View v,String c){
    var policy=new RulePlayPolicy();assertEquals(card(c),policy.choose(v).card());
    assertEquals(card(c),policy.chooseForContractTrial(v).card());
  }
  @Test void exactControlPointNotFixedTrickNumber(){
    var v1=replay(AWARD,B,M,HANDS,MUD,List.of(ONE));
    var v2=replay(AWARD,B,M,HANDS,MUD,List.of(ONE,TWO));
    assertEquals(2,new PlayFacts(v1).cards().outsideCount(mighty.model.Suit.HEART));
    assertEquals(0,new PlayFacts(v2).cards().outsideCount(mighty.model.Suit.HEART));
    with(false,true,()->expect(v2,"HQ"));
    with(true,false,()->{expect(v1,"HK");expect(v2,"DT");});
    with(true,false,()->{System.clearProperty(R);System.clearProperty(OLD);expect(v1,"HK");expect(v2,"DT");});
  }
  @Test void retainsJokerForRecoveryAndCashesMainAfterward(){
    var v=replay(AWARD,B,M,HANDS,MUD,List.of(ONE,TWO,THREE),List.of(p(1,"D9"),p(2,"DA"),p(3,"DQ"),p(4,"DJ")));
    var onLead=replay(AWARD,B,M,HANDS,MUD,List.of(ONE,TWO,THREE,FOUR));
    with(true,false,()->{expect(v,"JK");expect(onLead,"HQ");});
  }
  @Test void doesNotSpendJokerOnSecuredFriendWinner(){
    // Swap DA with friend's D9; all public prefix cards remain legal.
    var hands=new ArrayList<>(HANDS);
    hands.set(1,hands.get(1).replace("D9","DA"));hands.set(2,hands.get(2).replace("DA","D9"));
    var v=replay(AWARD,B,M,hands,MUD,List.of(ONE,TWO,THREE),List.of(p(1,"DA"),p(2,"D9"),p(3,"DQ"),p(4,"DJ")));
    with(true,false,()->expect(v,"D5"));
  }
  @Test void tracksLiveGunRiskWithoutCountingItAsSpent(){
    var v=replay(AWARD,B,M,HANDS,MUD,List.of(ONE,TWO));
    var facts=new PlayFacts(v);
    // The genuine live gun remains in the unseen cards; it must not be treated as spent.
    assertTrue(facts.cards().outsideCards().contains(mighty.game.rule.Rules.gun(NT)));
    with(true,false,()->assertTrue(NoTrumpMainFirstMightyCall.choose(v,facts).orElseThrow().reason().contains("live gun risk")));
  }
  @Test void forcedJokerCallIsNotCreditedAsARecovery() {
    var hands=new ArrayList<>(HANDS);
    hands.set(1,hands.get(1).replace("C7","C3"));
    hands.set(4,hands.get(4).replace("C3","C7"));
    var gun=new mighty.game.trick.PublicPlay(new mighty.game.Seat(1),
        new mighty.game.action.StandardPlay((mighty.model.StandardCard)card("C3"),true));
    var v=replay(AWARD,B,M,hands,MUD,List.of(ONE,TWO,THREE),
        List.of(gun,p(2,"C4"),p(3,"CK"),p(4,"CA")));
    with(true,false,()->{
      var facts=new PlayFacts(v);
      assertTrue(facts.conditions().jokerCalled());
      assertFalse(facts.winningActions().stream().anyMatch(a->a.card()==mighty.model.Joker.INSTANCE));
      assertTrue(NoTrumpMainControlMightyCall.afterCall(v,facts).isEmpty());
      expect(v,"JK");
    });
  }
}