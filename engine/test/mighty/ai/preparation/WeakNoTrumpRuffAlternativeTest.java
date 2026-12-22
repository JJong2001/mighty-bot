package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class WeakNoTrumpRuffAlternativeTest {
  static final Bid NT=new Bid(16,Trump.NO_TRUMP), SPADE=new Bid(18,Trump.SPADE);
  static final String OPTION=DiscardPlanExplorer.WEAK_NO_TRUMP_RUFF_ALTERNATIVE;
  static final String WEAK="S10 S9 S7 S5 S3 S2 HA H8 H6 JK D2 C3 C4";
  static final String STRONG="HA HK HQ H9 H3 CQ C8 C5 S4 JK C2 D3 D5";
  static final String D17="SA DA HK C4 C8 C9 C10 CJ CQ JK H5 DJ S2";

  @Test void creditsARequestedMightyOnlyInItsActualSuit(){
    var mighty = new CardFriend(CardParser.parse("SA"));
    var side = (StandardCard)CardParser.parse("H6");
    var main = (StandardCard)CardParser.parse("S2");
    assertTrue(DiscardPlanExplorer.spendsMightyOnSide(true,Suit.SPADE,
        DiscardPlanExplorer.Route.RECOVER,mighty,side,null));
    assertFalse(DiscardPlanExplorer.spendsMightyOnSide(true,Suit.SPADE,
        DiscardPlanExplorer.Route.MAIN_MIGHTY_INVITATION,mighty,main,null));
    assertFalse(DiscardPlanExplorer.spendsMightyOnSide(true,Suit.SPADE,
        DiscardPlanExplorer.Route.SPECIAL,mighty,(StandardCard)CardParser.parse("HA"),main));
  }

  @Test void rivalSideBidDoesNotSubstituteForAWeakMainHandoff(){
    var v = new DiscardView(new Seat(0), NT, CardParser.parseList(WEAK),
        List.of(new PublicBid(new Seat(4),new BidOffer(new Bid(16,Trump.HEART))),
            new PublicBid(new Seat(0),new BidOffer(NT))));
    withOption(false, () -> {
      var plan = new PreparationPlanner().chooseSampledKeeping(v);
      assertEquals(Optional.of(CardParser.parse("HA")), plan.openingLead());
      assertTrue(plan.secondLead().filter(c-> c.suit()==Suit.SPADE).isPresent());
    });
  }

  @Test void retainsARealRuffAlternativeAndBothPublicInvitations(){
    withOption(false,()->{
      var cards=view(WEAK);
      assertTrue(ContractChangeRules.canChange(NT,NT,SPADE,GamePhase.DISCARD));
      assertFalse(options(cards,false).stream().anyMatch(c->c.plan().contract().equals(SPADE)));
      assertFalse(options(cards,true).stream().anyMatch(c->c.plan().contract().equals(SPADE)));
      for (boolean sampled : List.of(false,true)) {
        var ps=options(cards,sampled).stream().filter(c->c.plan().contract().equals(NT))
            .filter(c->c.plan().friend().equals(new CardFriend(CardParser.parse("SA"))))
            .filter(c->Set.copyOf(c.plan().discarded()).equals(Set.copyOf(CardParser.parseList("D2 C3 C4"))))
            .toList();
        assertTrue(ps.stream().anyMatch(c->c.purpose().route()==DiscardPlanExplorer.Route.MAIN_MIGHTY_INVITATION
            && c.plan().openingLead().filter(x->x.suit()==Suit.SPADE).isPresent()));
        assertTrue(ps.stream().anyMatch(c->c.plan().openingLead().filter(x->x.equals(CardParser.parse("HA"))).isPresent()
            && c.plan().secondLead().filter(x->x.suit()==Suit.SPADE).isPresent()));
        assertFalse(ps.stream().anyMatch(c->c.plan().openingLead().filter(x->x.equals(CardParser.parse("H6"))).isPresent()));
      }
    });
    withOption(true,()->{
      var cards=view(WEAK);
      for(boolean sampled:List.of(false,true)){
        var plans=options(cards,sampled);
        var conversion=plans.stream().filter(c->c.plan().contract().equals(SPADE))
            .filter(c->c.plan().friend().equals(new CardFriend(CardParser.parse("DA")))).findFirst().orElseThrow();
        assertTrue(conversion.estimatedLosses()>1,"trial admission must not credit imaginary trump winners");
        assertEquals(List.of(CardParser.parse("C3"),CardParser.parse("C4"),CardParser.parse("D2")),conversion.plan().discarded());
        assertTrue(plans.stream().anyMatch(c->c.purpose().route()==DiscardPlanExplorer.Route.MAIN_MIGHTY_INVITATION
            && c.plan().openingLead().filter(x->x.suit()==Suit.SPADE).isPresent()
            && c.plan().friend().equals(new CardFriend(CardParser.parse("SA")))));
        assertTrue(plans.stream().anyMatch(c->c.plan().contract().equals(NT)
            && c.plan().openingLead().filter(x->x.equals(CardParser.parse("HA"))).isPresent()
            && c.plan().secondLead().filter(x->x.suit()==Suit.SPADE).isPresent()));
      }
    });
  }

  @Test void doesNotAlterTheEstablishedHeartAndD17CandidateSets(){
    for(String cards:List.of(STRONG,D17))for(boolean sampled:List.of(false,true)){
      var before=new ArrayList<PreparationPlan>();
      withOption(false,()->options(view(cards),sampled).forEach(c->before.add(c.plan())));
      withOption(true,()->assertEquals(before,options(view(cards),sampled).stream()
          .map(DiscardPlanExplorer.Candidate::plan).toList()));
      if(cards.equals(STRONG)&&!sampled)
        assertTrue(before.stream().anyMatch(p->p.contract().equals(NT)
            && p.friend().equals(new CardFriend(CardParser.parse("SA")))
            && p.openingLead().filter(x->x.equals(CardParser.parse("C5"))).isPresent()));
      if(cards.equals(D17)&&!sampled)
        assertTrue(before.stream().anyMatch(p->p.contract().equals(new Bid(20,Trump.NO_TRUMP))
            && p.publicReturn().isPresent()));
    }
  }
  static DiscardView view(String cards){return new DiscardView(new Seat(0),NT,CardParser.parseList(cards));}
  static List<DiscardPlanExplorer.Candidate> options(DiscardView view,boolean sampled){
    return sampled?new DiscardPlanExplorer().sampledCandidates(view,NT):new DiscardPlanExplorer().explore(view,NT);
  }
  static void withOption(boolean state,Runnable scenario){
    var old=System.getProperty(OPTION);
    try{System.setProperty(OPTION,Boolean.toString(state));scenario.run();}
    finally{if(old==null)System.clearProperty(OPTION);else System.setProperty(OPTION,old);}
  }
}
