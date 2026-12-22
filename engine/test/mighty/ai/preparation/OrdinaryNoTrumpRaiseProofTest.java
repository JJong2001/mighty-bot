package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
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

class OrdinaryNoTrumpRaiseProofTest {
  private static final String OPTION=NoTrumpRebidRisk.ORDINARY_RAISE_OPTION;
  private static final Bid N16=new Bid(16,Trump.NO_TRUMP), N17=new Bid(17,Trump.NO_TRUMP);
  private static final List<Card> MUD=CardParser.parseList("D2 D3 D4");
  private static List<Card> seen(String hand) {
    var result=new ArrayList<>(CardParser.parseList(hand));result.addAll(MUD);return result;
  }
  private static PreparationPlan plan(Bid bid) {
    return new PreparationPlan(bid,MUD,new CardFriend(CardParser.parse("SA")),"test",
        Optional.of((StandardCard)CardParser.parse("HA"))).withExactFriend();
  }
  private static void enabled(Runnable test) {
    var old=System.getProperty(OPTION);
    try {System.setProperty(OPTION,"true");test.run();}
    finally {if(old==null)System.clearProperty(OPTION);else System.setProperty(OPTION,old);}
  }
  @Test void singleBlockerAndTwoWaterCardsNeedProofEvenWithoutDoubleBlockerMarker() {
    var hand=seen("SQ SJ S10 S8 S6 S4 HA H8 H6 JK");
    assertFalse(NoTrumpRebidRisk.doubleBlockerExposure(hand,plan(N17)));
    enabled(()->{
      assertTrue(NoTrumpRebidRisk.requiresOrdinaryRaiseConfirmation(N16,hand,plan(N17)));
      assertTrue(NoTrumpRebidRisk.requiresPreparedConfirmation(N16,hand,plan(N17)));
      assertFalse(NoTrumpRebidRisk.requiresOrdinaryRaiseConfirmation(N16,hand,plan(N16)));
      assertFalse(NoTrumpRebidRisk.requiresOrdinaryRaiseConfirmation(N16,hand,plan(new Bid(20,Trump.NO_TRUMP))));
      assertFalse(NoTrumpRebidRisk.requiresOrdinaryRaiseConfirmation(new Bid(16,Trump.SPADE),hand,plan(N17)));
      assertFalse(NoTrumpRebidRisk.requiresOrdinaryRaiseConfirmation(N16,hand,plan(new Bid(18,Trump.SPADE))));
    });
  }
  @Test void ordinaryConfirmationDoesNotPenalizeTotallyControlledHandOrProhibitFull() {
    var hand=seen("SA HA HK HQ DA CA CK CQ CJ JK");
    var fullControl=new PreparationPlan(N17,MUD,SpecialFriend.NONE,"test");
    enabled(()->assertFalse(NoTrumpRebidRisk.requiresOrdinaryRaiseConfirmation(N16,hand,fullControl)));
  }
  @Test void expiredProofNeverPublishesUnconfirmedRaiseInTheComparisonOrFastPreparation() {
    var hand=seen("SQ SJ S10 S8 S6 S4 HA H8 H6 JK");
    enabled(()->{
      var clock=new java.util.concurrent.atomic.AtomicLong();
      var evaluator=PreparedRoundEvaluator.withResearchClock(()->clock.addAndGet(3_000_000_000L));
      assertEquals(plan(N16), evaluator.chooseDiscard(List.of(N16),hand,List.of(plan(N16),plan(N17)),List.of()));
      assertEquals(Double.NEGATIVE_INFINITY,evaluator.compareContracts(N16,hand,plan(N17),plan(N16),List.of()));
      var view=new DiscardView(new Seat(0),N16,hand);
      var sampled=new PreparationPlanner().chooseSampled(view,List.of(N16));
      assertFalse(NoTrumpRebidRisk.requiresOrdinaryRaiseConfirmation(N16,hand,sampled));
    });
  }
}
