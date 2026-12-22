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

  @Test void refinementKeepsExistingOrdinaryYieldInReferenceDeal() {
    var award = new mighty.game.bidding.Bid(16, NT);
    var first = row(1,NT,p(0,"C3"),p(1,"C9"),p(2,"CK"),p(3,"CQ"),p(4,"C2"));
    // Swap the buried and received cards to use the fixture's fixed-kitty mechanism;
    // final hand and burial preserve the original public/play state.
    var normalized = replay(award, award, SpecialFriend.FIRST_TRICK,
        List.of("C7 JK CA C6 C3 SA C8 H6 C5 CJ","S2 S8 C9 S7 S10 S6 H4 DJ C10 HJ",
            "CK DQ D2 DA D4 SK D7 H10 H8 H2","H3 D6 H9 D9 S9 HA SJ CQ SQ D8",
            "HK D5 C2 DK D10 C4 D3 S3 H7 S4"),
        "HQ S5 H5", List.of(first), List.of(p(2,"DA"),p(3,"D6"),p(4,"D3")));
    var oldR=System.getProperty(NoTrumpFriendWinnerYield.REFINED);
    var oldD=System.getProperty(YIELD);
    try {
      System.setProperty(NoTrumpFriendWinnerYield.REFINED,"false");
      System.clearProperty(YIELD);
      var policy=new RulePlayPolicy();
      var live=policy.choose(normalized);
      var cheap=policy.chooseForContractTrial(normalized);
      var facts=new PlayFacts(normalized);
      assertTrue(facts.passingActions(facts.legalActions()).contains(live));
      assertTrue(facts.passingActions(facts.legalActions()).contains(cheap));
      System.setProperty(YIELD,"true");
      assertBoth(normalized,"C5");
      System.setProperty(NoTrumpFriendWinnerYield.REFINED,"true");
      assertEquals(live,policy.choose(normalized));
      assertEquals(cheap,policy.chooseForContractTrial(normalized));
    } finally {
      restore(NoTrumpFriendWinnerYield.REFINED,oldR); restore(YIELD,oldD);
    }
  }


  @Test void refinementAvoidsActualCoverWithoutTradingAProvenMaster() {
    var v=at(OWN,List.of(entry()),p(3,"CK"),p(4,"H6"));
    var facts=new PlayFacts(v);
    var legal=facts.legalActions();
    var proposed=new PlayDecision(legal.stream().filter(a -> a.card().equals(card("SA")))
        .findFirst().orElseThrow(),"attempted cover");
    assertEquals(card("C4"),NoTrumpFriendWinnerYield.refine(v,facts,legal,() -> proposed)
        .action().card());

    var master=view(0,0,NT,16,"SA SK S9 HA H4 CA D6 D7 JK",BURIED,
        SpecialFriend.FIRST_TRICK,new RevealedFriend(new Seat(3)),List.of(entry()),
        List.of(p(3,"CK"),p(4,"H6")));
    var mf=new PlayFacts(master);
    var cover=new PlayDecision(mf.legalActions().stream().filter(a -> a.card().equals(card("SA")))
        .findFirst().orElseThrow(),"only master can follow suit");
    assertSame(cover,NoTrumpFriendWinnerYield.refine(master,mf,mf.legalActions(),() -> cover));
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
