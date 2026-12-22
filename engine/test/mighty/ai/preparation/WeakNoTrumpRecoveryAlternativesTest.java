package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class WeakNoTrumpRecoveryAlternativesTest {
  static final Bid NT = new Bid(16,Trump.NO_TRUMP);
  static final String OPTION = WeakNoTrumpRecoveryAlternatives.OPTION;
  static final String A="S10 S9 S7 S5 S3 S2 HA H8 H6 JK";
  static final String C="SQ SJ S10 S8 S6 S4 HA H8 H6 JK";
  static final String E="SA CQ CJ C10 C8 C6 HA H8 H6 JK";
  static final String F="SA HQ HJ H10 H8 CQ CJ C10 C8 JK";
  static final String BURIED="D2 D3 D4";

  static WeakNoTrumpRecoveryAlternatives.Exposure profile(String kept,String mud) {
    return WeakNoTrumpRecoveryAlternatives.exposure(CardParser.parseList(kept),CardParser.parseList(mud));
  }

  @Test void countsOrdinaryGapsUnderActualMightyDenomination() {
    var weak = profile(A,BURIED); var queen = profile(C,BURIED);
    assertEquals(3,weak.maxLongGaps(),"spade ace is Mighty rather than another ordinary blocker");
    assertEquals(1,queen.maxLongGaps());
    assertTrue(weak.needsInsuranceComparison());
    assertFalse(queen.needsInsuranceComparison());
    var clubQueen = profile("CQ CJ C10 C8 C6 C4 HA H8 H6 JK",BURIED);
    assertEquals(2,clubQueen.maxLongGaps(),"club ace remains ordinary in NT");
    assertFalse(clubQueen.needsInsuranceComparison());
    assertFalse(profile(E,BURIED).needsInsuranceComparison());
    var split=profile(F,BURIED);
    assertEquals(4,split.totalDevelopmentGaps());
    assertTrue(split.needsInsuranceComparison(),"do not spend the two specials on both suits");
  }

  @Test void doesNotCreditBuriedHonorAsOutsideNorAssumeStrongAlternateNeedsPromotion() {
    assertFalse(profile(A,"SK D2 D3").needsInsuranceComparison());
    assertFalse(profile("SK SQ SJ S8 S5 S2 HA H8 H6 JK",BURIED).needsInsuranceComparison());
    assertFalse(profile("H10 H9 H8 H7 H6 CA CK CQ CJ JK",BURIED).needsInsuranceComparison());
  }

  @Test void lowestLegalSuitedPlanAdmittedForActualComparisonWithoutChangingStructuralFallback() {
    var view = new DiscardView(new Seat(0),NT,CardParser.parseList(A+" "+BURIED));
    var exp=new DiscardPlanExplorer();
    var base=new ArrayList<PreparationPlan>();
    with(false,()->base.add(exp.sampled(view,NT)));
    with(true,()->{
      for(boolean sampled:List.of(false,true)){
        var options=sampled?exp.sampledCandidates(view,NT):exp.explore(view,NT);
        var suited=options.stream().filter(c->c.plan().contract().equals(new Bid(18,Trump.SPADE)))
            .filter(DiscardPlanExplorer.Candidate::requiresPairedRecovery).findFirst().orElseThrow();
        assertTrue(suited.estimatedLosses()>1);
        assertTrue(options.stream().noneMatch(c->c.requiresPairedRecovery() &&
            c.plan().contract().points()!=18));
        assertTrue(options.stream().anyMatch(c->c.plan().contract().equals(NT)));
      }
      assertEquals(base.get(0),exp.sampled(view,NT),"new suited trial must not become an unpriced fallback");
    });
  }

  @Test void optOutAndEstablishedMainRetainLegacyPlans() {
    var view=new DiscardView(new Seat(0),NT,CardParser.parseList("HA HK HQ H9 H3 CQ C8 C5 S4 JK C2 D3 D5"));
    var exp=new DiscardPlanExplorer();
    var before=new ArrayList<PreparationPlan>();
    with(false,()->exp.explore(view,NT).forEach(c->before.add(c.plan())));
    with(true,()->assertEquals(before,exp.explore(view,NT).stream().map(DiscardPlanExplorer.Candidate::plan).toList()));
  }

  private static void with(boolean active,Runnable action){
    var old=System.getProperty(OPTION);
    try { System.setProperty(OPTION,Boolean.toString(active));action.run(); }
    finally{if(old==null)System.clearProperty(OPTION);else System.setProperty(OPTION,old);}
  }
}
