package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.planning.MightySideResolution;
import mighty.ai.planning.NoTrumpControlPlan;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.PublicBid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.game.round.ChipEvaluation;
import mighty.game.deal.DeckFactory;
import mighty.model.*;
import org.junit.jupiter.api.Test;

final class MightySideResolutionTest {
  private static final Seat SELF=new Seat(0);
  private static final Bid AWARD=new Bid(15,Trump.DIAMOND), N17=new Bid(17,Trump.NO_TRUMP);
  private static final List<Card> BURIED=CardParser.parseList("S2 H3 H4");
  private static final List<Card> KNOWN=CardParser.parseList("DA DK DQ DJ D10 D8 D4 JK C3 C5 S2 H3 H4");
  private static final CardFriend MIGHTY=new CardFriend(CardParser.parse("SA"));

  private static boolean sidePlan(PreparationPlan p) {
    return p.reason().equals(MightySideResolution.ROUTE)&&p.contract().trump()==Trump.NO_TRUMP
        &&p.friend().equals(MIGHTY)&&p.openingLead().filter(c->c.suit()!=Suit.DIAMOND).isPresent();
  }

  @Test void separatesTheSideLossFromPromotionAndDoesNotSpendJokerTwice() {
    var strong=KNOWN.subList(0,10);
    assertEquals(List.of(CardParser.parse("C3")),MightySideResolution.openings(strong,BURIED,Suit.DIAMOND,MIGHTY));
    var points=CardParser.parseList("DA DK DQ DJ D10 D8 D4 JK C10 CQ");
    assertEquals(List.of(CardParser.parse("C10")),MightySideResolution.openings(points,BURIED,Suit.DIAMOND,MIGHTY));
    var weak=CardParser.parseList("D10 D9 D7 D5 D3 D2 JK HA H8 H6");
    assertTrue(MightySideResolution.openings(weak,BURIED,Suit.DIAMOND,MIGHTY).isEmpty());
    var noJoker=CardParser.parseList("DA DK DQ DJ D10 D8 D4 S5 C3 C5");
    assertTrue(MightySideResolution.openings(noJoker,BURIED,Suit.DIAMOND,MIGHTY).isEmpty());
    var ownMighty=CardParser.parseList("DA DK DQ DJ D10 D8 JK SA C3 C5");
    assertTrue(MightySideResolution.openings(ownMighty,BURIED,Suit.DIAMOND,MIGHTY).isEmpty());
    var thin=CardParser.parseList("DA DK D8 D4 JK C3 C5 HA H8 H6");
    var natural=NoTrumpControlPlan.naturalSweepResidual(thin,BURIED,Suit.DIAMOND);
    assertTrue(natural>NoTrumpControlPlan.analyze(thin,BURIED,Suit.DIAMOND).residualThreat());
    assertTrue(natural>=1);
    assertTrue(MightySideResolution.openings(thin,BURIED,Suit.DIAMOND,MIGHTY).isEmpty());
  }

  @Test void normalAndSampledGeneratorsKeepAlternativeDenominationAndMidrangeLevels() {
    var ex=new DiscardPlanExplorer();var v=new DiscardView(SELF,AWARD,KNOWN);
    for(var all:List.of(ex.explore(v,AWARD),ex.sampledCandidates(v,AWARD))) {
      assertTrue(all.stream().anyMatch(c->sidePlan(c.plan())&&c.plan().contract().equals(N17)));
      assertTrue(all.stream().anyMatch(c->sidePlan(c.plan())&&c.plan().contract().equals(new Bid(19,Trump.NO_TRUMP))));
      assertTrue(all.stream().anyMatch(c->c.plan().contract().equals(new Bid(19,Trump.DIAMOND))));
      assertTrue(all.stream().anyMatch(c->c.plan().contract().equals(N17)&&c.plan().openingLead()
          .filter(x->x.suit()==Suit.DIAMOND).isPresent()));
    }
  }

  @Test void finalContractAndOpeningArePricedTogetherAndSurviveExecution() {
    var seats=List.of(SELF,new Seat(1),new Seat(2),new Seat(3),new Seat(4));
    var auction=new ArrayList<PublicBid>();auction.add(new PublicBid(SELF,new BidOffer(AWARD)));
    for(int i=1;i<5;i++)auction.add(new PublicBid(seats.get(i),BidPass.INSTANCE));
    var balances=new HashMap<Seat,Integer>();seats.forEach(s->balances.put(s,40));
    var v=new DiscardView(SELF,AWARD,KNOWN,auction);
    var p=new PreparationPlanner(PreparedRoundEvaluator.withResearchClock(()->0L));
    try(var scoring=ChipEvaluation.bind(new ChipEvaluation.Table(seats,balances,0),SELF)) {
      var selected=p.choose(v,AWARD,List.of(AWARD));
      assertTrue(sidePlan(selected),selected.toString());
      var quick=p.chooseSampledConfirmed(v,List.of(AWARD));
      assertTrue(sidePlan(quick),quick.toString());
      var pool=DeckFactory.create().stream().filter(c->!KNOWN.contains(c)).toList();
      var r=PreparedRoundEvaluator.createRound(KNOWN.subList(0,10),AWARD,KNOWN.subList(10,13),pool,auction);
      r.takeKitty(SELF);
      PreparedRoundEvaluator.resolvePreparation(r,selected);
      assertEquals(selected.contract(),r.contract());
      assertEquals(MIGHTY,r.friendSelection().orElseThrow());
      assertEquals(selected.openingLead(),((mighty.game.observation.DeclarerInfo)r.currentView().privateInfo()).openingLead());
    }
  }

  @Test void expiredIndependentProofCannotApproveSideRaise() {
    var v=new DiscardView(SELF,AWARD,KNOWN);
    var ex=new DiscardPlanExplorer();
    var options=ex.explore(v,AWARD);
    var baseline=options.stream().map(DiscardPlanExplorer.Candidate::plan)
        .filter(p->p.contract().equals(AWARD)).findFirst().orElseThrow();
    var candidate=options.stream().map(DiscardPlanExplorer.Candidate::plan)
        .filter(p->sidePlan(p)&&p.contract().equals(N17)).findFirst().orElseThrow();
    var clock=new java.util.concurrent.atomic.AtomicLong();
    assertEquals(baseline,PreparedRoundEvaluator.withResearchClock(()->clock.addAndGet(3_000_000_000L))
        .compareMightySideResolution(List.of(AWARD),KNOWN,baseline,List.of(candidate),List.of()));
  }
}
