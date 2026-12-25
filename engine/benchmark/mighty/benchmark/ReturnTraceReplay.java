package mighty.benchmark;

import java.util.*;
import mighty.ai.play.*;
import mighty.game.Seat;
import mighty.game.round.RoundSettlement;
import mighty.game.trick.PublicPlay;

/** Fixed preparation. Compare at the same view, execute only the unforced live choice. */
public final class ReturnTraceReplay {
  public static void main(String[] args) {
    var policy = new RulePlayPolicy();
    var balances = new HashMap<Seat,Integer>();
    for (int i = 0; i < 5; i++) balances.put(new Seat(i),40);
    System.out.println("mask,seed,returnCard,branch,reason,firstDiff,live,trial,points,chips,back");
    for (int mask = 0; mask < 8; mask++) {
      for (int seed = 0; seed < Integer.parseInt(args[0]); seed++) {
        var round = LastWaterReplay.start((mask&4)!=0,(mask&2)!=0,(mask&1)!=0,seed);
        String returned = "", branch = "", reason = "", live = "", trial = "";
        int first = 0;
        for (int i = 0; i < 50; i++) {
          var view = round.currentView();
          var action = policy.choose(view);
          if (first == 0 || i == 5) {
            var alternate = policy.chooseForContractTrial(view);
            if (i == 5 || !alternate.equals(action)) {
              var traces = new ArrayList<TurnTrace>();
              var decision = policy.recommend(view,traces::add);
              if (!decision.action().equals(action)) throw new AssertionError("trace changed action");
              var trace = traces.get(0);
              if (i == 5) {
                if (!view.self().equals(new Seat(1))) throw new AssertionError("unexpected leader");
                returned = action.card().toCode();
                branch = trace.branch();
                reason = decision.reason().replace(',', '/');
              }
              if (first == 0 && !alternate.equals(action)) {
                first = i+1;
                live = trace.branch()+"/"+action.card().toCode();
                trial = alternate.card().toCode();
              }
            }
          }
          round.play(new PublicPlay(view.self(),action));
        }
        var r = round.result().orElseThrow();
        int net = RoundSettlement.settle(r,false,balances,0,new Random(seed)).ordinary().get(new Seat(0));
        System.out.printf("%d,%d,%s,%s,%s,%d,%s,%s,%d,%d,%b%n",mask,seed,returned,branch,reason,
            first,live,trial,r.teamPoints(),net,r.teamPoints()<=10);
      }
    }
  }
}
