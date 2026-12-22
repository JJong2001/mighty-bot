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

class F08TrumpPointExposureTest {
  private static final Trump T=Trump.HEART;
  private static final Bid BID=new Bid(16,T);
  private static final CardFriend FRIEND=new CardFriend(card("CJ"));
  private static final List<String> HANDS=List.of(
      "CA H9 H2 H6 HQ SA H8 S6 DJ H10", "CJ CQ SQ C9 CK S2 C8 D10 D9 C10",
      "C2 DK D5 D7 D6 D8 S5 D3 HA D4", "C3 S8 D2 DQ DA HK SJ S7 S10 C6",
      "C4 S9 SK H3 HJ H7 C5 JK C7 H5");
  private static final List<PublicTrick> FIRST=List.of(
      row(1,T,p(0,"CA"),p(1,"CJ"),p(2,"C2"),p(3,"C3"),p(4,"C4")));
  private static View at(List<String> hands,List<PublicTrick> history,String lead) {
    return replay(BID,BID,FRIEND,hands,"S4 H4 S3",history,List.of(p(0,lead)));
  }

  @Test void voidFriendDoesNotDonateSideHonorToUnsettledLowTrump() {
    var v=at(HANDS,FIRST,"H9");
    var f=new PlayFacts(v);
    var donation=f.legalActions().stream().filter(a->a.card().equals(card("D10"))).findFirst().orElseThrow();
    assertFalse(PointExposurePlan.allows(v,f,donation));
    var policy=new RulePlayPolicy();
    assertEquals(0,policy.choose(v).card().points());
    assertEquals(0,policy.chooseForContractTrial(v).card().points());
    assertEquals(0,policy.chooseForEarlyLossTrial(v).card().points());
  }

  @Test void securedHigherTrumpRemainsEligibleForPointSupport() {
    var hands=new ArrayList<>(HANDS);
    hands.set(0,hands.get(0).replace("H9","HA").replace("DJ","JK"));
    hands.set(2,hands.get(2).replace("HA","H9"));
    hands.set(4,hands.get(4).replace("JK","DJ"));
    var h=new ArrayList<>(FIRST);
    h.add(row(2,T,p(0,"SA"),p(1,"S2"),p(2,"S5"),p(3,"S7"),p(4,"S9")));
    h.add(row(3,T,new PublicPlay(new Seat(0),new JokerLead(Suit.HEART)),
        p(1,"D9"),p(2,"H9"),p(3,"HK"),p(4,"HJ")));
    var v=at(hands,h,"HA");
    var f=new PlayFacts(v);
    var donation=f.legalActions().stream().filter(a->a.card().equals(card("D10"))).findFirst().orElseThrow();
    assertTrue(f.isSecured(f.currentWinner().orElseThrow()));
    assertTrue(PointExposurePlan.allows(v,f,donation));
    var policy=new RulePlayPolicy();
    assertEquals(1,policy.chooseForContractTrial(v).card().points());
    assertEquals(1,policy.choose(v).card().points());
  }

  @Test void noSafeDiscardDoesNotInventAnIllegalAlternative() {
    var hands=new ArrayList<>(HANDS);
    hands.set(0,hands.get(0).replace("DJ","D9"));
    hands.set(1,"CJ CQ CK C10 SQ SK S10 DJ DK DQ");
    hands.set(2,hands.get(2).replace("DK","C9"));
    hands.set(3,hands.get(3).replace("DQ","C8").replace("S10","S2"));
    hands.set(4,hands.get(4).replace("SK","D10"));
    var v=at(hands,FIRST,"H9");
    var f=new PlayFacts(v);
    assertTrue(f.legalActions().stream().allMatch(a->a.card().points()>0));
    assertTrue(f.legalActions().stream().allMatch(a->PointExposurePlan.allows(v,f,a)));
    assertTrue(f.legalActions().contains(new RulePlayPolicy().choose(v)));
  }

  @Test void hiddenHigherTrumpSwapDoesNotChangePublicDecision() {
    var hands=new ArrayList<>(HANDS);
    hands.set(2,hands.get(2).replace("HA","HK"));
    hands.set(3,hands.get(3).replace("HK","HA"));
    var a=at(HANDS,FIRST,"H9"); var b=at(hands,FIRST,"H9");
    assertEquals(a.privateInfo(),b.privateInfo());
    assertEquals(a.context().history(),b.context().history());
    assertEquals(a.trick(),b.trick());
    assertEquals(new RulePlayPolicy().chooseForContractTrial(a),new RulePlayPolicy().chooseForContractTrial(b));
  }
}
