package mighty.ai.preparation;

import java.util.*;
import java.util.logging.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.game.round.ChipEvaluation;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;

/** Matched D04-R2. Same allocation seeds as phase 3; choices independent of those pools. */
public final class D04R2Replay {
  static void flags(String name) {
    D04RReplay.flags(false,name.equals("D04")||name.equals("BOTH"));
    System.setProperty(NoTrumpNamedAceAlternatives.OPTION, Boolean.toString(name.equals("R2")||name.equals("BOTH")));
    System.setProperty(NoTrumpFriendRecovery.OPTION,"false");
  }
  public static void main(String[] args) {
    boolean live=!args[0].startsWith("quick");
    boolean fixed=args[0].endsWith("fixed");
    int start=Integer.parseInt(args[1]),end=Integer.parseInt(args[2]),n=Integer.parseInt(args[3]);
    Logger log=Logger.getLogger("mighty.ai.contract");log.setLevel(Level.FINE);log.setUseParentHandlers(false);
    Handler h=new Handler(){public void publish(LogRecord r){
      var m=r.getMessage();if(m.contains("SAMPLED_FINALISTS")||m.contains("FINAL_SETTLEMENT")||m.contains("FINAL_PREPARATION")||m.contains("INSUFFICIENT")||m.contains("NO_COMPLETED_SAMPLE"))System.out.println("TRACE\t"+m);}
      public void close(){}public void flush(){}};
    h.setLevel(Level.FINE);log.addHandler(h);
    var forms=D04RReplay.forms();
    for(int i=start;i<Math.min(end,forms.size());i++){
      var f=forms.get(i);var v=new DiscardView(D04RReplay.ME,D04RReplay.BID,f.seen(),D04RReplay.AUCTION);
      var plans=new LinkedHashMap<String,PreparationPlan>();
      System.out.printf("FORM\t%s\t%s\t%s\t%s\t%s\t%s%n",f.id(),D04RReplay.cards(f.own()),D04RReplay.cards(f.kitty()),f.primary(),f.call(),f.side());
      for(String arm:List.of("BASE","D04","R2","BOTH")){
        flags(arm);var ex=new DiscardPlanExplorer();
        var inv=live?ex.explore(v,D04RReplay.BID):ex.sampledCandidates(v,D04RReplay.BID);
        var added=inv.stream().filter(NoTrumpNamedAceAlternatives::isCandidate).toList();
        var named=inv.stream().filter(c->c.plan().friend().equals(new CardFriend(f.ace()))&&c.plan().contract().equals(D04RReplay.BID)).toList();
        System.out.printf("CAND\t%s\t%s\t%s\t%d\t%d\t%s\t%s%n",f.id(),args[0],arm,inv.size(),added.size(),added.stream().map(c->c.plan()).toList(),named.stream().map(c->c.plan()).toList());
        long t=System.nanoTime();
        try(var frame=ChipEvaluation.bind(D04RReplay.TABLE,D04RReplay.ME)){
          var planner=fixed?new PreparationPlanner(new PreparedRoundEvaluator(()->0L)):new PreparationPlanner();
          var plan=live?planner.choose(v,D04RReplay.BID,List.of(D04RReplay.BID)):planner.chooseSampledConfirmed(v,List.of(D04RReplay.BID));
          plans.put(arm,plan);System.out.printf("SELECT\t%s\t%s\t%s\t%d\t%s%n",f.id(),args[0],arm,System.nanoTime()-t,plan);
        }
      }
      for(int j=0;j<n;j++){
        long seed=304100000L+i*10000L+j;
        var memo=new HashMap<List<Object>,D04RReplay.Outcome>();
        for(var e:plans.entrySet()){
          flags(e.getKey());var p=e.getValue();
          // R2 is generation only. Old D04 also affects subsequent play.
          var key=List.<Object>of(e.getKey().equals("D04")||e.getKey().equals("BOTH"),p.contract(),new HashSet<>(p.discarded()),p.friend(),p.openingLead(),p.secondLead(),p.publicReturn(),p.lateTossMain());
          var o=memo.computeIfAbsent(key,k->D04RReplay.replay(f,p,live,seed));
          System.out.printf("PLAY\t%s\t%s\t%d\t%s\t%d\t%d\t%d\t%b\t%b\t%s\t%d\t%d\t%d\t%d\t%d\t%b\t%d\t%s\t%s\t%s\t%s%n",
            f.id(),args[0],seed,e.getKey(),o.chips(),o.nominal(),o.points(),o.makes(),o.back(),o.friend(),o.friendSeat(),o.friendWins(),o.returnMain(),o.mainCash(),o.mainHeld(),o.allMainCash(),o.blockersRemoved(),o.mighty(),o.joker(),o.opening(),o.history());
        }
      }
      System.out.flush();
    }
  }
}