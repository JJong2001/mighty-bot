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

public class DefaultCheck {
  static void trial(String id,List<Card> own,List<Card> kitty,int type,long seed,String mode) {
    var seen=new ArrayList<>(own);seen.addAll(kitty);
    var v=new DiscardView(ME,N16,seen,bids(true));
    var ledger=table(CASH.get("equal"),0);
    for(int mask:new int[]{3}){
      // Mask 3 labels the expected packaged defaults. No overrides.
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
    trial("archive",exact().hands().get(ME),exact().kitty(),3,84600001,"live");
  }
}
