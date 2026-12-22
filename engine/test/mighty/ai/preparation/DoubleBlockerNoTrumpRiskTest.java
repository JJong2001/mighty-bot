package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import java.util.logging.*;
import mighty.ai.evaluation.NoTrumpRebidRisk;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.friend.*;
import mighty.game.observation.DiscardView;
import mighty.game.round.ChipEvaluation;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class DoubleBlockerNoTrumpRiskTest {
  private static final Seat SELF=new Seat(0);
  private static final Bid N16=new Bid(16,Trump.NO_TRUMP),N17=new Bid(17,Trump.NO_TRUMP);
  private static final List<Card> MUD=CardParser.parseList("D2 D3 D4");
  private static List<Card> seen(String h){
    var out=new ArrayList<>(CardParser.parseList(h));out.addAll(MUD);return out;
  }
  private static PreparationPlan plan(Bid b,String lead) {
    return new PreparationPlan(b,MUD,SpecialFriend.FIRST_TRICK,"test",
        Optional.of((StandardCard)CardParser.parse(lead))).withExactFriend();
  }

  @Test void marksMaterialMultipleOutsideHonorsIndependentlyOfSpecialOwnership() {
    var two=seen("CQ CJ C10 C8 HQ HJ H10 H8 SA JK");
    var one=seen("CQ CJ C10 C8 C6 C4 HA H8 H6 JK");
    var spadeOnlyOne=seen("SQ SJ S10 S8 S6 S4 HA H8 H6 JK");
    var mature=seen("CA CK CQ C8 C6 C4 HA H8 H6 JK");
    assertTrue(NoTrumpRebidRisk.doubleBlockerExposure(two,plan(N17,"C8")));
    assertTrue(NoTrumpRebidRisk.doubleBlockerExposure(one,plan(N17,"C4")));
    assertFalse(NoTrumpRebidRisk.doubleBlockerExposure(spadeOnlyOne,plan(N17,"S4")));
    assertFalse(NoTrumpRebidRisk.doubleBlockerExposure(mature,plan(N17,"H6")));
    assertTrue(NoTrumpRebidRisk.requiresPreparedConfirmation(N16,two,plan(N17,"C8")));
    assertFalse(NoTrumpRebidRisk.requiresDoubleBlockerConfirmation(N16,two,plan(N16,"C8")));
    assertFalse(NoTrumpRebidRisk.doubleBlockerExposure(two,plan(new Bid(18,Trump.CLUB),"H8")));
  }

  @Test void anAdmittedLongFullReturnStillExistsInsteadOfBeingVetoedByRiskMarker() {
    var hand=seen("CQ CJ C10 C8 C6 C4 H5 DA SA JK");
    var view=new DiscardView(SELF,N16,hand);
    var generated=new DiscardPlanExplorer().explore(view,N16);
    assertTrue(generated.stream().map(DiscardPlanExplorer.Candidate::plan)
        .anyMatch(p->p.contract().equals(new Bid(20,Trump.NO_TRUMP))
            &&p.publicReturn().isPresent()&&NoTrumpRebidRisk.doubleBlockerExposure(hand,p)));
  }

  @Test void sameDenominationRiseRequiresIndependentProofAndCanRetainCurrentBid() {
    var hand=seen("CQ CJ C10 C8 HQ HJ H10 H8 SA JK");
    var seats=List.of(SELF,new Seat(1),new Seat(2),new Seat(3),new Seat(4));
    var auction=new ArrayList<PublicBid>();auction.add(new PublicBid(SELF,new BidOffer(N16)));
    for(int i=1;i<5;i++)auction.add(new PublicBid(seats.get(i),BidPass.INSTANCE));
    var ledger=new ChipEvaluation.Table(seats,Map.of(SELF,40,seats.get(1),40,seats.get(2),40,seats.get(3),40,seats.get(4),40),0);
    var current=plan(N16,"C8");var rise=plan(N17,"C8");var suited=plan(new Bid(18,Trump.CLUB),"H8");
    var log=Logger.getLogger("mighty.ai.contract");var old=log.getLevel();var messages=new ArrayList<String>();
    var handler=new Handler(){public void publish(LogRecord r){messages.add(r.getMessage());}public void flush(){}public void close(){}};
    log.setLevel(Level.FINE);log.addHandler(handler);
    try(var scoring=ChipEvaluation.bind(ledger,SELF)){
      var result=PreparedRoundEvaluator.withResearchClock(()->0L).chooseDiscard(List.of(N16),hand,
          List.of(current,rise,suited),auction);
      assertTrue(messages.stream().anyMatch(m->m.contains("PREPARED_UPGRADE_CONFIRM")&&m.contains("pairs=24")),messages.toString());
      assertTrue(messages.stream().anyMatch(m->m.contains("DOUBLE_BLOCKER_DENOMINATION")),messages.toString());
      // There is no unconditional rule that forces the suited candidate or a rise.
      assertNotEquals(N17,result.contract(),result.toString());
      var clock=new java.util.concurrent.atomic.AtomicLong();
      assertEquals(current,PreparedRoundEvaluator.withResearchClock(()->clock.addAndGet(3_000_000_000L))
          .chooseDiscard(List.of(N16),hand,List.of(current,rise,suited),auction));
    }finally{log.removeHandler(handler);log.setLevel(old);}
  }
}
