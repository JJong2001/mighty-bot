package mighty.ai.preparation;

import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.game.bidding.BiddingResult;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.DiscardView;
import mighty.game.round.*;
import mighty.model.Card;

/** Matched autonomous plans on the original S06 allocation streams. */
public final class S06RReplay {
  static final String FLAG=NoTrumpFriendRecovery.OPTION;

  static PreparationPlan plan(S06Replay.Deal d, boolean archive, String mode, boolean enabled) {
    System.setProperty(FLAG,Boolean.toString(enabled));
    var seen=new ArrayList<>(d.hands().get(S06Replay.ME));
    seen.addAll(d.kitty());
    var view=new DiscardView(S06Replay.ME,S06Replay.N16,seen,S06Replay.bids(archive));
    var t=S06Replay.table(S06Replay.CASH.get("equal"),0);
    try(var frame=ChipEvaluation.bind(t,S06Replay.ME)){
      long start=System.nanoTime();
      var planner=new PreparationPlanner();
      var p=switch(mode){
        case "live" -> planner.choose(view,S06Replay.N16,List.of(S06Replay.N16));
        case "keeping" -> planner.chooseSampledKeeping(view);
        case "fast" -> planner.chooseSampled(view,List.of(S06Replay.N16));
        default -> planner.chooseSampledConfirmed(view,List.of(S06Replay.N16));
      };
      long elapsed=System.nanoTime()-start;
      var explorer=new DiscardPlanExplorer();
      var options=mode.equals("live")?explorer.explore(view,S06Replay.N16):explorer.sampledCandidates(view,S06Replay.N16);
      System.out.printf("PLAN\t%s\t%s\t%b\t%d\t%d\t%s\t%s%n",archive?"archive":"rep",mode,enabled,elapsed,options.size(),p,options.stream().map(DiscardPlanExplorer.Candidate::plan).toList());
      return p;
    }
  }

  static void replay(S06Replay.Deal d,boolean archive,long seed,String mode,boolean enabled,PreparationPlan p){
    System.setProperty(FLAG,Boolean.toString(enabled));
    var t=S06Replay.table(S06Replay.CASH.get("equal"),0);
    var r=RoundState.start(S06Replay.ORDER,new BiddingResult(S06Replay.ME,S06Replay.N16),d.hands(),d.kitty(),S06Replay.bids(archive));
    r.takeKitty(S06Replay.ME);
    try(var l=ChipEvaluation.bind(t,S06Replay.ME);var draw=ChipEvaluation.withDraw(d.hands(),d.kitty())){
      PreparedRoundEvaluator.applyPreparation(r,p);
      var applied=((mighty.game.observation.DeclarerInfo)r.currentView().privateInfo()).discardedCards();
      if(!Set.copyOf(applied).equals(Set.copyOf(p.discarded()))||!r.friendSelection().orElseThrow().equals(p.friend()))throw new IllegalStateException("plan mismatch");
      (mode.equals("live")?S06Replay.LIVE:S06Replay.QUICK).playToEnd(r);
      var result=r.result().orElseThrow();
      var solo=r.friendSelection().orElseThrow()==SpecialFriend.NONE;
      int chips=ChipEvaluation.projection(result,solo,S06Replay.ME).immediate();
      System.out.printf("R\t%s\t%d\t%s\t%b\t%d\t%d\t%b\t%b\t%s\t%s\t%s\t%s\t%s\t%s\t%s%n",archive?"archive":"rep",seed,mode,enabled,chips,result.teamPoints(),result.succeeded(),result.teamPoints()<=result.contract().points()-10,result.contract(),r.friendSelection().orElseThrow(),p.reason(),p.discarded(),d.hands(),d.kitty(),r.history());
    }
  }
  public static void main(String[] args){
    int n=Integer.parseInt(args[0]);String mode=args[1];
    var exact=S06Replay.exact();
    for(boolean archive:List.of(false,true)){
      var original=archive?exact:S06Replay.fresh(S06Replay.REP,S06Replay.KIT,306060000L);
      var a=plan(original,archive,mode,false);
      var b=plan(original,archive,mode,true);
      for(int i=archive?-1:0;i<n;i++){
        var seed=i<0?S06Replay.ARCHIVE:(archive?306070000L:306060000L)+i;
        var d=i<0?exact:S06Replay.fresh(original.hands().get(S06Replay.ME),original.kitty(),seed);
        replay(d,archive,seed,mode,false,a);
        replay(d,archive,seed,mode,true,b);
      }
    }
  }
}
