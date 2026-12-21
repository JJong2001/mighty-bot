package mighty.ai.bidding;

import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.game.GamePhase;
import mighty.game.deal.DeckFactory;
import mighty.game.round.ChipEvaluation;
import mighty.game.trick.PublicPlay;
import mighty.model.Card;
import mighty.model.Joker;

public final class D07RecoveryTiming {
  public static void main(String[] args) {
    var deck = new ArrayList<>(DeckFactory.create());
    Collections.shuffle(deck,new Random(17501482));
    var hands=new LinkedHashMap<mighty.game.Seat,List<Card>>();
    for(int j=0;j<5;j++)hands.put(D07Cohort.SEATS.get(j),List.copyOf(deck.subList(10*j,10*j+10)));
    var deal=D07Cohort.archived(hands,List.copyOf(deck.subList(50,53)),"recovery","seed");
    var r=D07Cohort.start(deal);
    try(var ledger=ChipEvaluation.bind(D07Cohort.LEDGER,D07Cohort.ME);
        var draw=ChipEvaluation.withDraw(deal.hands(),deal.kitty())){
      D07Cohort.flags(0,false);
      PreparedRoundEvaluator.applyPreparation(r,deal.plan());
      while(r.phase()==GamePhase.PLAY) {
        var view=r.currentView();
        if(view.trickNumber().value()==2 && view.self().equals(D07Cohort.ME)
            && !view.trick().isEmpty() && view.hand().contains(Joker.INSTANCE)) {
          var policy=D07Cohort.POLICY;
          // Same immutable public-state request, order balanced within mode; flag write not timed.
          for(boolean cheap:new boolean[]{true,false}) {
            int warm=40,count=100;long[][] ms=new long[2][count];String[] acts=new String[2];
            for(int k=-warm;k<count;k++)for(int step=0;step<2;step++) {
              int mask=(step+k+warm)%2;D07Cohort.flags(mask,false);
              long t=System.nanoTime();
              var action=cheap?policy.chooseForContractTrial(view):policy.choose(view);
              long ns=System.nanoTime()-t;
              acts[mask]=action.toString();
              if(k>=0)ms[mask][k]=ns;
            }
            for(int i=0;i<2;i++) {
              Arrays.sort(ms[i]);
              System.out.printf("TIMING\t%b\t%d\t%d\t%.3f\t%.3f\t%s%n",cheap,i,count,
                (ms[i][49]+ms[i][50])/2000.0,ms[i][94]/1000.0,acts[i]);
            }
          }
          return;
        }
        r.play(new PublicPlay(view.self(),D07Cohort.POLICY.chooseForContractTrial(view)));
      }
    }
    throw new IllegalStateException("missing reproducing turn");
  }
}
