package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import mighty.ai.PersonalStrategyDefaults;
import mighty.ai.evaluation.EvaluationOptions;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.friend.*;
import mighty.game.observation.DiscardView;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class NoTrumpFriendRecoveryTest {
  private static final Bid N16=new Bid(16,Trump.NO_TRUMP);
  private static final String FLAG=NoTrumpFriendRecovery.OPTION;
  private static DiscardView view(String hand){
    return new DiscardView(new Seat(0),N16,CardParser.parseList(hand));
  }
  @Test void addsBoundedLegalAlternativesWithoutDeletingLegacySolo() {
    var prior=System.getProperty(FLAG);
    try{
      System.setProperty(FLAG,"false");
      assertFalse(PersonalStrategyDefaults.report().get(FLAG));
      var cache=EvaluationOptions.snapshot();
      var v=view("SA DA SQ H5 S6 D3 JK H6 H7 CQ D5 D6 SK");
      var explorer=new DiscardPlanExplorer();
      for(boolean quick:List.of(false,true)){
        System.setProperty(FLAG,"false");
        var off=quick?explorer.sampledCandidates(v,N16):explorer.explore(v,N16);
        assertTrue(off.stream().noneMatch(NoTrumpFriendRecovery::isCandidate));
        System.setProperty(FLAG,"true");
        assertTrue(PersonalStrategyDefaults.report().get(FLAG));
        assertNotEquals(cache,EvaluationOptions.snapshot());
        var on=quick?explorer.sampledCandidates(v,N16):explorer.explore(v,N16);
        assertTrue(on.containsAll(off));
        var added=on.stream().filter(NoTrumpFriendRecovery::isCandidate).toList();
        assertEquals(2,added.size());
        assertTrue(added.stream().allMatch(c->c.requiresPairedRecovery()
            && c.plan().exactFriend() && c.plan().contract().equals(N16)
            && c.plan().openingLead().orElseThrow().equals(CardParser.parse("D3"))
            && Set.copyOf(c.plan().discarded()).equals(Set.copyOf(CardParser.parseList("CQ H5 H6")))));
        assertTrue(added.stream().anyMatch(c->c.plan().friend()==SpecialFriend.FIRST_TRICK));
        assertTrue(added.stream().anyMatch(c->c.plan().friend().equals(new CardFriend(CardParser.parse("DK")))));
        assertEquals(SpecialFriend.NONE, explorer.sampled(v,on).friend());
      }
    }finally{if(prior==null)System.clearProperty(FLAG);else System.setProperty(FLAG,prior);}
  }
  @Test void establishedOneLossSoloIsNotDisplaced() {
    var prior=System.getProperty(FLAG);
    try{
      var v=view("SA D2 HA CA CK CQ CJ CT C9 JK D3 D4 S2");
      var explorer=new DiscardPlanExplorer();
      for(boolean quick:List.of(false,true)){
        System.setProperty(FLAG,"false");
        var off=quick?explorer.sampledCandidates(v,N16):explorer.explore(v,N16);
        System.setProperty(FLAG,"true");
        var on=quick?explorer.sampledCandidates(v,N16):explorer.explore(v,N16);
        assertEquals(off,on);
        assertTrue(on.stream().anyMatch(c->c.plan().friend()==SpecialFriend.NONE));
      }
    }finally{if(prior==null)System.clearProperty(FLAG);else System.setProperty(FLAG,prior);}
  }
}
