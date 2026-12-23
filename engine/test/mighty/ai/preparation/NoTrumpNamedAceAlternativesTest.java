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
class NoTrumpNamedAceAlternativesTest {
  static final String R2=NoTrumpNamedAceAlternatives.OPTION;
  static final String OLD="mighty.experimental.noTrumpNamedAcePromotion";
  static final Bid N16=new Bid(16,Trump.NO_TRUMP);
  static DiscardView view(String cards){return new DiscardView(new Seat(0),N16,CardParser.parseList(cards));}
  static final DiscardView E=view("SA CQ CJ CT C8 C6 HA H8 H6 JK D2 D3 S4");
  static void restore(String key,String value){if(value==null)System.clearProperty(key);else System.setProperty(key,value);}
  @Test void separateDirectAndSidePathsInBothModes() {
    var prior=System.getProperty(R2); var old=System.getProperty(OLD);
    try {
      System.setProperty(R2,"false");System.setProperty(OLD,"false");
      assertFalse(PersonalStrategyDefaults.report().get(R2));
      var key=EvaluationOptions.snapshot();
      for(boolean quick:List.of(false,true)){
        System.setProperty(R2,"false");
        var x=new DiscardPlanExplorer();
        var off=quick?x.sampledCandidates(E,N16):x.explore(E,N16);
        System.setProperty(R2,"true");
        assertTrue(PersonalStrategyDefaults.report().get(R2));
        assertFalse(PersonalStrategyDefaults.report().get(OLD));
        assertNotEquals(key,EvaluationOptions.snapshot());
        var on=quick?x.sampledCandidates(E,N16):x.explore(E,N16);
        assertTrue(on.containsAll(off));
        var paths=NoTrumpNamedAceAlternatives.comparisonPlans(E,on);
        assertEquals(3,paths.size());
        assertEquals(1,paths.stream().map(p->Set.copyOf(p.discarded())).distinct().count());
        assertTrue(paths.stream().anyMatch(p->p.friend()==SpecialFriend.FIRST_TRICK
            &&p.openingLead().orElseThrow().equals(CardParser.parse("C6"))));
        assertTrue(paths.stream().anyMatch(p->p.friend().equals(new CardFriend(CardParser.parse("CA")))
            &&p.openingLead().orElseThrow().equals(CardParser.parse("C6"))&&p.secondLead().isEmpty()));
        assertTrue(paths.stream().anyMatch(p->p.friend().equals(new CardFriend(CardParser.parse("CA")))
            &&p.openingLead().orElseThrow().equals(CardParser.parse("HA"))
            &&p.secondLead().orElseThrow().equals(CardParser.parse("C6"))));
        assertTrue(on.stream().filter(NoTrumpNamedAceAlternatives::isCandidate)
            .allMatch(c->c.requiresPairedRecovery()&&c.plan().exactFriend()));
        assertEquals(x.sampled(E,off),x.sampled(E,on));
      }
    }finally{restore(R2,prior);restore(OLD,old);}
  }
  @Test void deduplicatedOldSideStillCompetesWithFirstAndDirect() {
    var prior=System.getProperty(R2);var old=System.getProperty(OLD);
    try{
      System.setProperty(OLD,"true");System.setProperty(R2,"true");
      var x=new DiscardPlanExplorer();
      for(var candidates:List.of(x.explore(E,N16),x.sampledCandidates(E,N16))){
        var paths=NoTrumpNamedAceAlternatives.comparisonPlans(E,candidates);
        assertEquals(3,paths.size());
        assertTrue(paths.stream().anyMatch(p->p.reason().equals("SIDE_ENTRY")));
        assertTrue(paths.stream().anyMatch(p->p.reason().equals("NAMED_ACE_DIRECT")));
        assertTrue(paths.stream().anyMatch(p->p.friend()==SpecialFriend.FIRST_TRICK));
      }
    }finally{restore(R2,prior);restore(OLD,old);}
  }
  @Test void independentShapesAndStrongSoloGuard(){
    var prior=System.getProperty(R2);
    try{
      System.setProperty(R2,"true");
      var x=new DiscardPlanExplorer();
      for(var hand:List.of(
          "SA CQ CT C8 C6 HA H8 H6 D6 JK D2 D3 S4",
          "SA CJ CT C9 C8 C6 HA H8 H6 JK D2 D3 S4",
          "SA CK CQ CT C9 C8 C6 H8 H6 JK D2 D3 S4",
          "SA CQ CJ CT C9 C8 C7 C6 JK H8 D2 D3 S4")){
        var v=view(hand);var paths=NoTrumpNamedAceAlternatives.comparisonPlans(v,x.sampledCandidates(v,N16));
        assertTrue(paths.stream().anyMatch(p->p.friend().equals(new CardFriend(CardParser.parse("CA")))
            &&p.openingLead().orElseThrow().suit()==mighty.model.Suit.CLUB),hand);
      }
      for(var hand:List.of(
          "SA D2 HA CA CK CQ CJ CT C9 JK D3 D4 S2",
          "S2 CQ CJ CT C8 C6 HA H8 H6 JK D2 D3 S4",
          "SA CQ CJ CT C8 C6 HA H8 H6 H3 D2 D3 S4")){
        var v=view(hand);assertTrue(NoTrumpNamedAceAlternatives.comparisonPlans(v,x.sampledCandidates(v,N16)).isEmpty(),hand);
      }
    }finally{restore(R2,prior);}
  }
}
