package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import mighty.ai.evaluation.NoTrumpRebidRisk;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.observation.DiscardView;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class PairedRecoveryFallbackInvariantTest {
  private static final Bid N16=new Bid(16,Trump.NO_TRUMP);
  // Exact legal engine-generated plans from a representative hand; only
  // structural scores are changed to isolate the secondary fallback branch.
  // This is an invariant regression, not a naturally observed ranking.
  private static DiscardPlanExplorer.Candidate loss(DiscardPlanExplorer.Candidate c,int estimate){
    return new DiscardPlanExplorer.Candidate(c.purpose(),c.plan(),c.secondCallsJoker(),c.lines(),
        c.support(),estimate,c.buriedPoints(),c.recoveryTops(),c.outsidePrimary(),c.requiresPairedRecovery());
  }

  @Test void riskFallbackCannotReturnAnUnpricedNewNamedAceArm(){
    String flag=NoTrumpNamedAceAlternatives.OPTION;
    String prior=System.getProperty(flag);
    try {
      System.setProperty(flag,"true");
      var v=new DiscardView(new Seat(0),N16,
          CardParser.parseList("SA CQ CJ CT C8 C6 HA H8 H6 JK D2 D3 S4"));
      var explorer=new DiscardPlanExplorer();
      var c=explorer.sampledCandidates(v,N16);
      var stay=c.stream().filter(x->x.plan().contract().equals(N16)
          && x.purpose().route()==DiscardPlanExplorer.Route.FIRST_TRICK).findFirst().orElseThrow();
      var raise=c.stream().filter(x->x.plan().contract().equals(new Bid(17,Trump.NO_TRUMP))
          && x.purpose().route()==DiscardPlanExplorer.Route.FIRST_TRICK).findFirst().orElseThrow();
      var newArm=c.stream().filter(x->x.purpose().route()==DiscardPlanExplorer.Route.NAMED_ACE_DIRECT)
          .findFirst().orElseThrow();
      assertTrue(NoTrumpRebidRisk.requiresMidrangeConfirmation(N16,v.hand(),raise.plan()));
      assertTrue(newArm.requiresPairedRecovery());
      var ranked=List.of(loss(raise,0),loss(newArm,1),loss(stay,2));
      // The risk marker requires returning to the current contract; a cheaper
      // unproved new plan must not enter through this alternate fallback.
      assertEquals(stay.plan(),explorer.sampled(v,ranked));
      System.setProperty(flag,"false");
      assertEquals(stay.plan(),explorer.sampled(v,List.of(loss(raise,0),loss(stay,2))));
    } finally {if(prior==null)System.clearProperty(flag);else System.setProperty(flag,prior);}
  }
}
