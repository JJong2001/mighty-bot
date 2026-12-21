package mighty.ai.evaluation;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import mighty.ai.evaluation.PreparedRoundEvaluator.ResolvedPreparation;
import mighty.ai.play.RulePlayPolicy;
import mighty.ai.preparation.*;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.round.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class PreparationReplayMemoTest {
  private static final List<Card> OWN = CardParser.parseList("SA SJ DA D8 HK H4 CQ CJ C10 C9 C8 C4 JK");
  private static final Bid NT = new Bid(16,Trump.NO_TRUMP);
  private static final List<Bid> HISTORY = List.of(NT);
  private static final List<Seat> SEATS = List.of(new Seat(0),new Seat(1),new Seat(2),new Seat(3),new Seat(4));
  private static final Seat SELF=SEATS.get(0);
  private static List<Card> unseen(){
    return DeckFactory.create().stream().filter(c->!OWN.contains(c)).toList();
  }
  private static RoundService service() {
    return new RoundService(new RuleDiscardPolicy(),new RuleFriendPolicy(),new RulePlayPolicy()::chooseForContractTrial);
  }
  private static void clear(Runnable run) {
    var before=System.getProperty(PreparationReplayMemo.BYPASS);
    try {System.clearProperty(PreparationReplayMemo.BYPASS);run.run();}
    finally {restore(PreparationReplayMemo.BYPASS,before);}
  }
  private static void restore(String k,String s) {
    if(s==null)System.clearProperty(k); else System.setProperty(k,s);
  }

  @Test void identicalCheapReplayKeepsExactPaymentAndHistoryButDifferentDrawDoesNotHit() {
    clear(() -> {
      var pool=unseen();
      var r=PreparedRoundEvaluator.createRound(OWN.subList(0,10),NT,OWN.subList(10,13),pool);
      r.takeKitty(SELF);
      var plan=PreparedRoundEvaluator.resolvePreparation(r,new PreparationPlan(NT,
          CardParser.parseList("SJ D8 H4"),new CardFriend(CardParser.parse("CA")),"test",
          Optional.of((StandardCard)CardParser.parse("DA"))));
      var pay=new ChipEvaluation.Table(SEATS,Map.of(SELF,40,SEATS.get(1),5,SEATS.get(2),10,
          SEATS.get(3),8,SEATS.get(4),95),3);
      var policy=service();
      var memo=new PreparationReplayMemo();
      var calls=new AtomicInteger();
      java.util.function.Supplier<PreparationReplayMemo.Replay> compute=()->{
        calls.incrementAndGet();
        var board=PreparedRoundEvaluator.createRound(OWN.subList(0,10),NT,OWN.subList(10,13),pool);
        board.takeKitty(SELF);
        PreparedRoundEvaluator.applyPreparation(board,plan);
        policy.playToEnd(board);
        return PreparationReplayMemo.Replay.of(board);
      };
      try(var outer=ChipEvaluation.bind(pay,SELF);var seats=ChipEvaluation.synthetic()){
        try(var draw=ChipEvaluation.withDraw(pool,"same")){
          var expected=compute.get();
          var first=memo.trial(OWN,HISTORY,List.of(),pool,plan,policy,compute);
          var second=memo.trial(OWN,HISTORY,List.of(),pool,plan,policy,compute);
          assertEquals(expected,first);
          assertSame(first,second);
          assertEquals(2,calls.get());
        }
        try(var draw=ChipEvaluation.withDraw(pool,"not-same")){
          memo.trial(OWN,HISTORY,List.of(),pool,plan,policy,compute);
          assertEquals(3,calls.get());
        }
      }
    });
  }

  @Test void incompletePlayIsNotCachedOrCountedAsCompletedLoan() {
    clear(()->{
      var memo=new PreparationReplayMemo();
      var pool=unseen();
      var plan=new ResolvedPreparation(List.of(),List.of(),List.of(),SpecialFriend.NONE);
      var policy=service();
      var calls=new AtomicInteger();
      for(int i=0;i<2;i++) assertNull(memo.trial(OWN,HISTORY,List.of(),pool,plan,policy,()->{
        calls.incrementAndGet();return null;
      }));
      assertEquals(2,calls.get());
      memo.legacyPair(pool,false);
      assertTrue(memo.loan(1).isEmpty());
      memo.legacyPair(pool,true);
      memo.legacyPair(pool,true);
      assertEquals(List.of(pool),memo.loan(1));
      assertTrue(memo.loan(2).isEmpty());
    });
  }

  @Test void requestOptionsAuctionAndPlaybackPolicyArePartOfTheReuseBoundary() {
    clear(()->{
      var key="mighty.experimental.trialJokerRecovery";
      var before=System.getProperty(key);
      var memo=new PreparationReplayMemo();
      var pool=unseen();
      var plan=new ResolvedPreparation(List.of(),List.of(),List.of(),SpecialFriend.NONE);
      var result=new RoundResult(SELF,NT,Optional.empty(),
          Map.of(SELF,20,SEATS.get(1),0,SEATS.get(2),0,SEATS.get(3),0,SEATS.get(4),0),0);
      var returned=new PreparationReplayMemo.Replay(result,List.of(),new ChipEvaluation.Projection(1,1,Optional.empty()));
      var c=new AtomicInteger();
      java.util.function.Supplier<PreparationReplayMemo.Replay> compute=()->{c.incrementAndGet();return returned;};
      var policy=service();
      try {
        System.setProperty(key,"false");
        memo.trial(OWN,HISTORY,List.of(),pool,plan,policy,compute);
        memo.trial(OWN,HISTORY,List.of(),pool,plan,policy,compute);
        assertEquals(1,c.get());
        System.setProperty(key,"true");
        memo.trial(OWN,HISTORY,List.of(),pool,plan,policy,compute);
        memo.trial(OWN,HISTORY,List.of(),pool,plan,service(),compute);
        var visible=List.of(new PublicBid(SELF,new BidOffer(NT)));
        memo.trial(OWN,HISTORY,visible,pool,plan,policy,compute);
        assertEquals(4,c.get());
        System.setProperty(PreparationReplayMemo.BYPASS,"true");
        var bypass=new PreparationReplayMemo();
        bypass.trial(OWN,HISTORY,visible,pool,plan,policy,compute);
        bypass.trial(OWN,HISTORY,visible,pool,plan,policy,compute);
        assertEquals(6,c.get());
      } finally {restore(key,before);System.clearProperty(PreparationReplayMemo.BYPASS);}
    });
  }
}