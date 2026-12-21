package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.View;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class D15FriendWinnerYieldTest {
  private static final Trump NT=Trump.NO_TRUMP;
  private static final String ROTATION=NoTrumpMightyRotation.OPTION;
  private static final String YIELD=NoTrumpFriendWinnerYield.OPTION;
  private static final String OWN="SA SK S9 HA H4 CA C9 C4 JK";
  private static final String BURIED="SJ D9 HQ";

  @Test void f01AndF02ProtectConsecutiveFriendMasterLeads() {
    var first=entry();
    var kings=row(2,NT,p(3,"CK"),p(4,"H6"),p(0,"C4"),p(1,"D8"),p(2,"C6"));
    withFlags(() -> {
      assertBoth(at(OWN,List.of(first),p(3,"CK"),p(4,"H6")),"C4");
      assertBoth(at("SA SK S9 HA H4 CA C9 JK",List.of(first,kings),p(3,"CJ"),p(4,"D10")),"C9");
    });
  }

  @Test void f03UncertainFriendLeadLeavesD08RotationInCharge() {
    withFlags(() -> {
      var position=at(OWN,List.of(entry()),p(3,"C10"),p(4,"H6"));
      assertNotYield(position);
      assertBoth(position,"SA");
    });
  }

  @Test void f04LastPlayerNeedsNoProofThatExternalHighCardsWereSpent() {
    var first=row(1,NT,p(0,"C3"),p(1,"CQ"),p(2,"C7"),p(3,"CJ"),p(4,"DQ"));
    var last=view(0,0,NT,16,OWN,BURIED,SpecialFriend.FIRST_TRICK,
        new RevealedFriend(new Seat(1)),List.of(first),List.of(p(1,"C10"),p(2,"C5"),p(3,"C2"),p(4,"D4")));
    withFlags(() -> assertBoth(last,"C4"));
  }

  @Test void f05AnUnseenEffectiveJokerPreventsTheGuarantee() {
    withFlags(() -> {
      assertNotYield(at(OWN.replace(" JK"," H8"),List.of(entry()),p(3,"CK"),p(4,"H6")));
      assertNotYield(at(OWN.replace("SA ","H8 "),List.of(entry()),p(3,"CK"),p(4,"H6")));
    });
  }

  @Test void f06SameRuleOnAnotherSuitAndAllowsAnExposedPointShed() {
    var first=row(1,NT,p(0,"D3"),p(1,"C7"),p(2,"D7"),p(3,"DQ"),p(4,"D8"));
    var position=at("SA SK S9 HA H4 DA D10 D4 JK",List.of(first),p(3,"DK"),p(4,"H6"));
    var spadeEntry=row(1,NT,p(0,"S3"),p(1,"D6"),p(2,"S7"),p(3,"SQ"),p(4,"S8"));
    var spades=at("SA S9 S4 HA H4 CA CJ C5 JK",List.of(spadeEntry),p(3,"SK"),p(4,"H6"));
    withFlags(() -> {
      assertBoth(position,"D10");
      assertBoth(spades,"S4");
    });
  }

  private static mighty.game.trick.PublicTrick entry(){
    return row(1,NT,p(0,"C3"),p(1,"D5"),p(2,"C7"),p(3,"CQ"),p(4,"C8"));
  }

  private static View at(String hand,List<mighty.game.trick.PublicTrick> history,
                         mighty.game.trick.PublicPlay... trick) {
    return view(0,0,NT,16,hand,BURIED,SpecialFriend.FIRST_TRICK,
        new RevealedFriend(new Seat(3)),history,List.of(trick));
  }

  private static void assertNotYield(View v) {
    var facts=new PlayFacts(v);
    assertTrue(NoTrumpFriendWinnerYield.choose(v,facts,facts.legalActions()).isEmpty());
  }

  private static void assertBoth(View v,String code) {
    var policy=new RulePlayPolicy();
    assertEquals(card(code),policy.choose(v).card());
    assertEquals(card(code),policy.chooseForContractTrial(v).card());
  }

  private static void withFlags(Runnable body) {
    var oldYield=System.getProperty(YIELD); var oldRotation=System.getProperty(ROTATION);
    try {
      System.setProperty(YIELD,"true"); System.setProperty(ROTATION,"true"); body.run();
    } finally {
      restore(YIELD,oldYield); restore(ROTATION,oldRotation);
    }
  }

  private static void restore(String key,String value) {
    if(value==null) System.clearProperty(key); else System.setProperty(key,value);
  }
}
