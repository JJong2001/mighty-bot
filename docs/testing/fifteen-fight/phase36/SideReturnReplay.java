package mighty.ai.preparation;

import static mighty.ai.preparation.S06Replay.*;
import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.data.CardParser;
import mighty.game.bidding.BiddingResult;
import mighty.game.friend.CardFriend;
import mighty.game.round.*;

/** Fixed preparation only. All subsequent choices are made by the policies. */
public final class SideReturnReplay {
  private static final String[] FLAGS = {"sideAceReturnRecovery", "jokerCoveredSingleton",
      "lowSideReturn", "shedOnLowReturn"};

  public static void main(String[] args) {
    int count=Integer.parseInt(args[0]);
    boolean live=args[1].equals("live");
    var ledger=table(CASH.get("equal"),0);
    var plan=new PreparationPlan(N16,CardParser.parseList("C4 CQ H2"),new CardFriend(card("DA")),
        "NAMED_ACE_SIDE",Optional.of(card("HA")),Optional.of(card("D2"))).withExactFriend();
    System.out.println("seed,mask,points,chips,plays");
    for(int i=-1;i<count;i++) {
      long seed=i<0?361002L:367000L+i;
      var deal=fresh(CardParser.parseList("D2 DK C4 H2 HA C3 SA S9 D5 JK"),
          CardParser.parseList("D10 CQ SK"),seed);
      for(int mask:new int[]{0,1,3,7,11,15}) {
        for(int j=0;j<FLAGS.length;j++)
          System.setProperty("mighty.experimental."+FLAGS[j],String.valueOf((mask&(1<<j))!=0));
        var r=RoundState.start(ORDER,new BiddingResult(ME,N16),deal.hands(),deal.kitty(),bids(true));
        r.takeKitty(ME);
        try(var l=ChipEvaluation.bind(ledger,ME);var draw=ChipEvaluation.withDraw(deal.hands(),deal.kitty())){
          PreparedRoundEvaluator.applyPreparation(r,plan);
          (live?LIVE:QUICK).playToEnd(r);
          var end=r.result().orElseThrow();
          var plays=new StringJoiner("/");
          for(var t:r.history()){
            var trick=new StringJoiner(" ");
            for(var p:t.cards())trick.add(p.seat().index()+":"+p.action().card().toCode());
            plays.add(trick.toString());
          }
          System.out.println(seed+","+mask+","+end.teamPoints()+","+
              ChipEvaluation.projection(end,false,ME).immediate()+","+plays);
        }
      }
    }
  }
}
