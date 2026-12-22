package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import mighty.game.Seat;
import mighty.game.action.JokerLead;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.observation.View;
import mighty.game.trick.PublicPlay;
import mighty.game.trick.PublicTrick;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class D18EarlyLossTimingTest {
  private static final String KEY = EarlyLossTiming.OPTION;
  private static final List<String> TRUMP_HANDS = List.of(
      "SA JK HA CA CK CQ CJ C10 C9 D2", "C4 C3 H9 C2 D6 C6 C7 SQ HQ H3",
      "D5 C5 C8 S9 D9 HK H7 HJ S4 S6", "S7 H10 DA S2 H6 SJ D8 H2 D10 D7",
      "SK S10 DK S5 DJ S8 H4 H5 DQ H8");
  private static final List<String> NT_HANDS = List.of(
      "SA JK HA HK HQ CA CK CQ CJ D2", "S8 C2 DJ DK SJ C8 D7 D9 S3 H2",
      "SQ H5 S4 D8 H8 H7 C4 D6 H3 H4", "S2 D5 S6 H10 H9 S9 C5 D10 S7 C7",
      "S5 HJ SK C9 C10 DQ H6 S10 C6 DA");

  private static List<PublicTrick> trumpHistory() {
    var t=Trump.CLUB;
    return List.of(
        row(1,t,p(0,"HA"),p(1,"H9"),p(2,"HJ"),p(3,"H6"),p(4,"H4")),
        row(2,t,p(0,"SA"),p(1,"SQ"),p(2,"S9"),p(3,"S7"),p(4,"S5")),
        row(3,t,new PublicPlay(new Seat(0),new JokerLead(Suit.CLUB)),p(1,"C2"),p(2,"C8"),p(3,"D7"),p(4,"H5")),
        row(4,t,p(0,"CA"),p(1,"C3"),p(2,"C5"),p(3,"D8"),p(4,"H8")),
        row(5,t,p(0,"CK"),p(1,"C4"),p(2,"S4"),p(3,"H2"),p(4,"S8")),
        row(6,t,p(0,"CQ"),p(1,"C6"),p(2,"S6"),p(3,"H10"),p(4,"DQ")),
        row(7,t,p(0,"CJ"),p(1,"C7"),p(2,"D5"),p(3,"D10"),p(4,"S10")));
  }

  private static List<PublicTrick> ntHistory() {
    var t=Trump.NO_TRUMP;
    return List.of(
        row(1,t,p(0,"HA"),p(1,"H2"),p(2,"H3"),p(3,"H9"),p(4,"HJ")),
        row(2,t,p(0,"HK"),p(1,"C2"),p(2,"H5"),p(3,"H10"),p(4,"H6")),
        row(3,t,p(0,"HQ"),p(1,"C8"),p(2,"H4"),p(3,"S2"),p(4,"DQ")),
        row(4,t,p(0,"CA"),p(1,"D9"),p(2,"C4"),p(3,"C5"),p(4,"C10")),
        row(5,t,p(0,"CK"),p(1,"D7"),p(2,"D6"),p(3,"C7"),p(4,"C9")),
        row(6,t,p(0,"CQ"),p(1,"S8"),p(2,"D8"),p(3,"S6"),p(4,"C6")));
  }

  private static View position(Trump t, int points,List<String> hands,List<PublicTrick> history) {
    var bid=new Bid(points,t);
    return replay(bid,bid,new CardFriend(card("HJ")),hands,
        t==Trump.CLUB?"S3 D3 D4":"C3 D3 D4",history);
  }
  private static void checkEarlier(View v) {
    var policy=new RulePlayPolicy();
    var old=System.getProperty(KEY);
    try {
      System.setProperty(KEY,"false");
      assertNotEquals(card("D2"),policy.chooseForContractTrial(v).card());
      System.setProperty(KEY,"true");
      assertEquals(card("D2"),policy.chooseForContractTrial(v).card());
      assertEquals(card("D2"),policy.choose(v).card());
    } finally {
      if(old==null)System.clearProperty(KEY);else System.setProperty(KEY,old);
    }
  }

  @Test void trumpRecoversWithRemainingMasterTrumps() {
    checkEarlier(position(Trump.CLUB,15,TRUMP_HANDS,trumpHistory()));
  }

  @Test void noTrumpRetainsMightyAndJokerToRecover() {
    checkEarlier(position(Trump.NO_TRUMP,16,NT_HANDS,ntHistory()));
  }

  @Test void fullContractCannotBudgetAnyLoss() {
    var v=position(Trump.NO_TRUMP,20,NT_HANDS,ntHistory());
    var f=new PlayFacts(v);
    var baseline=new PlayDecision(f.legalActions().stream().filter(a->a.card().equals(card("SA"))).findFirst().orElseThrow(),"master");
    assertEquals(baseline,EarlyLossTiming.prefer(v,f,f.legalActions(),baseline));
  }

  @Test void noTrumpWithoutOwnRecoveryDoesNotDeliberatelyConcede() {
    var h=new ArrayList<>(ntHistory()); var t=Trump.NO_TRUMP;
    h.add(row(7,t,p(0,"SA"),p(1,"S3"),p(2,"S4"),p(3,"S7"),p(4,"S5")));
    h.add(row(8,t,new PublicPlay(new Seat(0),new JokerLead(Suit.CLUB)),
        p(1,"DJ"),p(2,"H7"),p(3,"D5"),p(4,"S10")));
    var v=position(t,16,NT_HANDS,h);
    var f=new PlayFacts(v);
    var baseline=new PlayDecision(f.legalActions().stream().filter(a->a.card().equals(card("CJ"))).findFirst().orElseThrow(),"master");
    assertEquals(baseline,EarlyLossTiming.prefer(v,f,f.legalActions(),baseline));
  }

  @Test void extendedOptionCanPayBeforeTheLastFiveCards() {
    var v=position(Trump.CLUB,15,TRUMP_HANDS,trumpHistory().subList(0,4));
    assertEquals(6,v.hand().size());
    var policy=new RulePlayPolicy();
    var key=EarlyLossTiming.EXTENDED_OPTION;
    var prior=System.getProperty(key);
    try {
      System.setProperty(key,"false");
      assertEquals(card("CK"),policy.choose(v).card());
      assertEquals(card("CK"),policy.chooseForContractTrial(v).card());
      System.clearProperty(key); // Ordinary launcher uses the adopted default.
      assertEquals(card("D2"),policy.choose(v).card());
      assertEquals(card("D2"),policy.chooseForContractTrial(v).card());
    } finally {
      if(prior==null)System.clearProperty(key);else System.setProperty(key,prior);
    }
  }

  @Test void representativeOpeningAlreadyUsesEarlyLossWithoutExperimentalOption() {
    var v=view(0,0,Trump.NO_TRUMP,16,"SA D2 HA CA CK CQ CJ C10 C9 JK","S2 H2 D3",
        mighty.game.friend.SpecialFriend.NONE,mighty.game.friend.NoFriend.INSTANCE,List.of(),List.of());
    var policy=new RulePlayPolicy();
    var key=EarlyLossTiming.EXTENDED_OPTION;
    var prior=System.getProperty(key);
    try {
      for(boolean enabled:List.of(false,true)){
        System.setProperty(key,Boolean.toString(enabled));
        assertEquals(card("D2"),policy.choose(v).card());
        assertEquals(card("D2"),policy.chooseForContractTrial(v).card());
      }
      var full=view(0,0,Trump.NO_TRUMP,20,"SA D2 HA CA CK CQ CJ C10 C9 JK","S2 H2 D3",
          mighty.game.friend.SpecialFriend.NONE,mighty.game.friend.NoFriend.INSTANCE,List.of(),List.of());
      var facts=new PlayFacts(full);
      var cash=new PlayDecision(facts.legalActions().stream().filter(a->a.card().equals(card("CA"))).findFirst().orElseThrow(),"cash");
      assertEquals(cash,EarlyLossTiming.prefer(full,facts,facts.legalActions(),cash));
    } finally {
      if(prior==null)System.clearProperty(key);else System.setProperty(key,prior);
    }
  }
  @Test void hiddenSwapDoesNotChangeSamePublicDecision() {
    var original=position(Trump.NO_TRUMP,16,NT_HANDS,ntHistory());
    var other=new ArrayList<>(NT_HANDS);
    other.set(1,other.get(1).replace("DJ","D5"));
    other.set(3,other.get(3).replace("D5","DJ"));
    var same=position(Trump.NO_TRUMP,16,other,ntHistory());
    assertEquals(original.privateInfo(),same.privateInfo());
    assertEquals(original.context().history(),same.context().history());
    assertEquals(original.context().friendStatus(),same.context().friendStatus());
    assertEquals(original.context().playOrder().seats(),same.context().playOrder().seats());
    var policy=new RulePlayPolicy();
    assertEquals(policy.chooseForContractTrial(original),policy.chooseForContractTrial(same));
  }
}
