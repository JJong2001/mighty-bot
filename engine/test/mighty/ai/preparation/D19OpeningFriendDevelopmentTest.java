package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import mighty.ai.PersonalStrategyDefaults;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.play.RulePlayPolicy;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.observation.*;
import mighty.game.round.ChipEvaluation;
import mighty.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class D19OpeningFriendDevelopmentTest {
  private static final Seat SELF=new Seat(0);
  private static final Bid BID=new Bid(16,Trump.DIAMOND);
  private static final List<Card> KEPT=CardParser.parseList("D9 D5 SA HK DA D4 D7 DQ H4 D2");
  private static final List<Card> BURIED=CardParser.parseList("C9 CJ CQ");
  private static final StandardCard LEAD=(StandardCard)CardParser.parse("H4");
  private static final CardFriend JK=new CardFriend(Joker.INSTANCE), HA=new CardFriend(CardParser.parse("HA"));
  private static final ChipEvaluation.Table TABLE=new ChipEvaluation.Table(
      List.of(SELF,new Seat(1),new Seat(2),new Seat(3),new Seat(4)),
      Map.of(SELF,40,new Seat(1),40,new Seat(2),40,new Seat(3),40,new Seat(4),40),0);
  private static DiscardView view() {
    var seen=new ArrayList<Card>(KEPT);seen.addAll(BURIED);
    return new DiscardView(SELF,BID,seen,List.of(new PublicBid(SELF,new BidOffer(BID))));
  }
  private static PreparationPlan base() {
    return new PreparationPlan(BID,BURIED,JK,"baseline",Optional.of(LEAD));
  }

  @Test void generatesThreeCoherentPlansOnSameDevelopmentLead() {
    var v=view();
    assertTrue(PromotionFriendComparison.developmentEligible(v,base()));
    var group=PromotionFriendComparison.developmentGroup(v.hand(),base(),LEAD);
    assertEquals(List.of(JK,SpecialFriend.FIRST_TRICK,HA),group.stream().map(c->c.plan().friend()).toList());
    for(var c:group) {
      assertTrue(c.plan().exactFriend());
      assertEquals(Optional.of(LEAD),c.plan().openingLead());
      assertEquals(BURIED,c.plan().discarded());
      assertEquals(BID,c.plan().contract());
    }
  }

  @Test void existingFirstOrNamedChoiceIsNotResetToJokerBeforeComparison() {
    var v=view();
    var first=PromotionFriendComparison.developmentGroup(v.hand(),base(),LEAD).get(1).plan();
    var ace=PromotionFriendComparison.developmentGroup(v.hand(),base(),LEAD).get(2).plan();
    assertEquals(SpecialFriend.FIRST_TRICK,PromotionFriendComparison.developmentBase(v,first,base()).friend());
    assertEquals(HA,PromotionFriendComparison.developmentBase(v,ace,base()).friend());
    assertTrue(PromotionFriendComparison.developmentStudy(v,first,true,0).isEmpty());
  }

  @Test void actualSettlementCanJustifyEntryWithoutPrescribedRouteOrImmediateRecovery() {
    var old=Collections.nCopies(4,new PromotionFriendComparison.Trial(0,false,false));
    var better=List.of(new PromotionFriendComparison.Trial(6,false,false,PromotionFriendComparison.Recovery.STALLED),
        new PromotionFriendComparison.Trial(4,false,false),new PromotionFriendComparison.Trial(0,false,false),
        new PromotionFriendComparison.Trial(-2,false,false));
    assertTrue(PromotionFriendComparison.developmentGain(old,better,4));
    assertFalse(PromotionFriendComparison.developmentGain(old,List.of(
        new PromotionFriendComparison.Trial(12,true,false),new PromotionFriendComparison.Trial(-2,true,false),
        new PromotionFriendComparison.Trial(0,true,false),new PromotionFriendComparison.Trial(0,true,false)),4));
    assertFalse(PromotionFriendComparison.developmentGain(old,Collections.nCopies(4,
        new PromotionFriendComparison.Trial(5,true,true)),4));
  }

  @Test void excludesOrdinaryOpeningOwnJokerAndMissingMighty() {
    var v=view();var x=new ArrayList<>(v.hand());
    x.set(x.indexOf(CardParser.parse("HK")),CardParser.parse("HA"));
    assertFalse(PromotionFriendComparison.developmentEligible(new DiscardView(SELF,BID,x),base()));
    x=new ArrayList<>(v.hand());x.set(x.indexOf(CardParser.parse("D2")),Joker.INSTANCE);
    assertFalse(PromotionFriendComparison.developmentEligible(new DiscardView(SELF,BID,x),base()));
    x=new ArrayList<>(v.hand());x.set(x.indexOf(CardParser.parse("SA")),CardParser.parse("S3"));
    assertFalse(PromotionFriendComparison.developmentEligible(new DiscardView(SELF,BID,x),base()));
  }

  @Test void realPreparationRefinesToFirstFriendAndOpeningIsExecuted() {
    var v=view();var saved=System.getProperty(PromotionFriendComparison.FLAG+".budgetMillis");
    try(var ledger=ChipEvaluation.bind(TABLE,SELF)) {
      System.setProperty(PromotionFriendComparison.FLAG+".budgetMillis","30000");
      var chosen=PromotionFriendComparison.refine(v,base(),true);
      assertEquals(SpecialFriend.FIRST_TRICK,chosen.friend());
      assertTrue(chosen.exactFriend());
      assertEquals(Optional.of(LEAD),chosen.openingLead());
      var pool=DeckFactory.create().stream().filter(c->!v.hand().contains(c)).toList();
      var r=PreparedRoundEvaluator.createRound(KEPT,BID,BURIED,pool,v.auction());
      r.takeKitty(SELF); PreparedRoundEvaluator.resolvePreparation(r,chosen);
      assertEquals(SpecialFriend.FIRST_TRICK,r.friendSelection().orElseThrow());
      assertEquals(LEAD,new RulePlayPolicy().choose(r.currentView()).card());
      assertEquals(LEAD,new RulePlayPolicy().chooseForContractTrial(r.currentView()).card());
    } finally {
      if(saved==null)System.clearProperty(PromotionFriendComparison.FLAG+".budgetMillis");
      else System.setProperty(PromotionFriendComparison.FLAG+".budgetMillis",saved);
    }
  }
}
