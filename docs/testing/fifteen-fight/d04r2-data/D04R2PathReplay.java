package mighty.ai.preparation;
import java.util.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.observation.DiscardView;
import mighty.model.*;

/** Forced diagnostic from actual generated shortlist, never from the realized distribution. */
public final class D04R2PathReplay {
  public static void main(String[] args) {
    int first=Integer.parseInt(args[0]),end=Integer.parseInt(args[1]),n=Integer.parseInt(args[2]);
    var forms=D04RReplay.forms();
    D04R2Replay.flags("R2");
    for(int i=first;i<Math.min(end,forms.size());i++){
      var f=forms.get(i);var v=new DiscardView(D04RReplay.ME,D04RReplay.BID,f.seen(),D04RReplay.AUCTION);
      var plans=NoTrumpNamedAceAlternatives.comparisonPlans(v,new DiscardPlanExplorer().sampledCandidates(v,D04RReplay.BID));
      if(plans.isEmpty())continue;
      for(var p:plans) System.out.printf("PATH\t%s\t%s%n",f.id(),p);
      for(int j=0;j<n;j++){
        long seed=304100000L+i*10000L+j;
        for(var p:plans){
          var label=p.friend()==SpecialFriend.FIRST_TRICK?"FIRST":p.secondLead().isPresent()?"SIDE":"DIRECT";
          var o=D04RReplay.replay(f,p,false,seed);
          var pool=new ArrayList<>(DeckFactory.create());pool.removeAll(f.seen());Collections.shuffle(pool,new Random(seed));
          // Offline stratification only, actual seat known after replay. For
          // main call, the ally needs at least two cards in that suit at deal
          // start (one used on entry); prior side trick may reduce this.
          var suit=p.secondLead().or(()->p.openingLead()).orElseThrow().suit();
          int held=o.friendSeat()>0?(int)pool.subList((o.friendSeat()-1)*10,o.friendSeat()*10).stream()
              .filter(c->c instanceof StandardCard s&&s.suit()==suit).count():0;
          System.out.printf("DIAG\t%s\t%d\t%s\t%d\t%b\t%b\t%d\t%d\t%d\t%s\t%s%n",f.id(),seed,label,o.chips(),o.makes(),o.back(),held,o.returnMain(),o.friendSeat(),p,o.history());
        }
      }
      System.out.flush();
    }
  }
}
