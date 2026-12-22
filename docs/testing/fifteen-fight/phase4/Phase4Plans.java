package mighty.ai.preparation;

import static mighty.ai.preparation.S06Replay.*;
import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.data.CardParser;
import mighty.game.bidding.BiddingResult;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.DiscardView;
import mighty.game.round.*;
import mighty.model.*;

public class Phase4Plans {
  static void options(int mask) {
    String[] keys={NoTrumpFriendRecovery.OPTION,"mighty.experimental.stagedFriendRecovery",
      NoTrumpNamedAceAlternatives.OPTION,"mighty.experimental.preserveDenominationProof"};
    for(int i=0;i<4;i++)System.setProperty(keys[i],Boolean.toString((mask&(1<<i))!=0));
  }
  static void trial(String id,List<Card> own,List<Card> kitty,int type,long seed,String mode) {
    var seen=new ArrayList<>(own);seen.addAll(kitty);
    var v=new DiscardView(ME,N16,seen,bids(true));
    var ledger=table(CASH.get("equal"),0);
    for(int mask:type==0?new int[]{0,3,12,15}:new int[]{0,type,15}){
      options(mask);
      var planner=mode.equals("live")?new PreparationPlanner():
          new PreparationPlanner(PreparedRoundEvaluator.withResearchClock(()->0L));
      long t=System.nanoTime();
      PreparationPlan plan;
      try(var l=ChipEvaluation.bind(ledger,ME)){
        plan=switch(mode){
          case "keep" -> planner.chooseSampledKeeping(v);
          case "full" -> planner.chooseSampledConfirmed(v,List.of(N16));
          default -> planner.choose(v,N16,List.of(N16));
        };
      }
      long ms=(System.nanoTime()-t)/1000000;
      System.out.println("PLAN\t"+id+"\t"+mode+"\t"+mask+"\t"+ms+"\t"+plan+"\t"+seen);
      for(int i=0;i<2;i++){
        var deal=id.equals("archive")&&i==0?exact():fresh(own,kitty,seed+i);
        for(boolean live:List.of(false,true)){
          var r=RoundState.start(ORDER,new BiddingResult(ME,N16),deal.hands(),kitty,bids(true));r.takeKitty(ME);
          try(var l=ChipEvaluation.bind(ledger,ME);var draw=ChipEvaluation.withDraw(deal.hands(),kitty)){
            PreparedRoundEvaluator.applyPreparation(r,plan);
            (live?LIVE:QUICK).playToEnd(r);
            var end=r.result().orElseThrow();
            int chips=ChipEvaluation.projection(end,r.friendSelection().orElseThrow()==SpecialFriend.NONE,ME).immediate();
            System.out.println("R\t"+id+"\t"+mode+"\t"+mask+"\t"+i+"\t"+live+"\t"+chips+"\t"+end.teamPoints()+"\t"+end.succeeded()+"\t"+end.contract()+"\t"+r.friendSelection());
          }
        }
      }
    }
  }
  public static void main(String[] args){
    String mode=args[0];
    if(!mode.equals("keep")){
      trial("archive",exact().hands().get(ME),exact().kitty(),3,84600001,mode);
      trial("solo",REP,KIT,0,84600003,mode);
      trial("loss",CardParser.parseList("D2 DK C4 H2 HA C3 SA S9 D5 JK"),CardParser.parseList("D10 CQ SK"),12,84600005,mode);
      trial("gain",CardParser.parseList("S7 C9 CK SJ D5 DQ SQ SK SA DK"),CardParser.parseList("D4 HA JK"),12,84600007,mode);
      return;
    }
    int s=0,d=0;
    for(long seed=84500000;seed<84505000 && (s<8||d<8);seed++){
      var deck=new ArrayList<>(DeckFactory.create());deck.remove(card("SA"));deck.remove(Joker.INSTANCE);
      Collections.shuffle(deck,new Random(seed));
      var hand=new ArrayList<>(deck.subList(0,11));hand.add(card("SA"));hand.add(Joker.INSTANCE);
      Collections.shuffle(hand,new Random(seed+99));
      options(15);
      var v=new DiscardView(ME,N16,hand,bids(true));
      var plans=new DiscardPlanExplorer().sampledCandidates(v,N16);
      boolean recovery=plans.stream().anyMatch(NoTrumpFriendRecovery::isCandidate);
      boolean ace=plans.stream().anyMatch(NoTrumpNamedAceAlternatives::isCandidate);
      if(recovery && s<8)s++;else if(!recovery && ace && d<8)d++;else continue;
      trial((recovery?"S":"D")+seed,hand.subList(0,10),hand.subList(10,13),recovery?3:12,seed*2,mode);
    }
  }
}
