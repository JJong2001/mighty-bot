package mighty.ai.preparation;

import java.util.*;
import java.util.logging.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.game.Seat;
import mighty.game.round.ChipEvaluation;

/** E01 inventory and ablation traces on the branch actually exercised by E02. */
public final class E04AnchorTrace {
  public static void main(String[] args) {
    var logger=Logger.getLogger("mighty.ai.contract");
    logger.setLevel(Level.FINE);logger.setUseParentHandlers(false);
    var log=new Handler(){
      @Override public void publish(LogRecord r) {
        if(r.getMessage().matches("^(E0[234] |PREPARED_UPGRADE_CONFIRM|EXPLICIT_FRIEND_ALTERNATIVE|TRUMP_INSURANCE).*"))
          System.out.println(r.getMessage());
      }
      @Override public void flush(){}
      @Override public void close(){}
    };
    log.setLevel(Level.FINE);logger.addHandler(log);
    System.setProperty(PreparationPlanner.JOINT_CONTRACT_PLANNING,"true");
    System.setProperty("mighty.experimental.noTrumpNamedAcePromotion","true");
    var self=new Seat(0);
    var seats=java.util.stream.IntStream.range(0,5).mapToObj(Seat::new).toList();
    var balances=new LinkedHashMap<Seat,Integer>();seats.forEach(s->balances.put(s,40));
    if(args.length!=0&&args[0].equals("inventory")){
      var r=E01Trace.round(false);var v=r.discardView(self);
      var extras=new ArrayList<DiscardPlanExplorer.Candidate>();
      var before=new DiscardPlanExplorer().explore(v,r.contractHistory().get(0));
      var after=new DiscardPlanExplorer().exploreWithBurials(v,r.contractHistory().get(0),extras);
      if(!before.equals(after))throw new AssertionError("ordinary fallback changed");
      System.out.println("ORDINARY "+before.size());
      for(var c:extras)System.out.println("PROTECTED "+c.describe()+" buriedPoints="+c.buriedPoints()
          +" recovery="+c.recoveryTops()+" purpose="+c.purpose());
      return;
    }
    var table=new ChipEvaluation.Table(seats,balances,0);
    boolean noclock=args.length!=0&&args[0].equals("noclock");
    for(int i=0;i<6;i++){
      if(args.length>1&&i!=Integer.parseInt(args[1]))continue;
      var r=E01Trace.round(false);var history=r.contractHistory();
      System.setProperty(OperationalBurialAlternatives.OPTION,Boolean.toString(i==1||i==5));
      System.setProperty("mighty.experimental.cacheCompletedRiskProofs",Boolean.toString(i==2||i==5));
      System.setProperty("mighty.experimental.sharedPreparationDeadline",Boolean.toString(i>=3));
      System.setProperty("mighty.verification.originalPreparationBank",Boolean.toString(i==3));
      System.out.printf("ARM\t%c\t%s%n",'A'+i,noclock?"noclock":"live");
      var planner=noclock?new PreparationPlanner(new PreparedRoundEvaluator(()->0)):new PreparationPlanner();
      try(var ledger=ChipEvaluation.bind(table,self)){
        long t=System.nanoTime();
        var p=planner.choose(r.discardView(self),history.get(0),history);
        System.out.printf(Locale.ROOT,"SELECT\t%c\t%.3f\t%s%n",'A'+i,(System.nanoTime()-t)/1e6,p);
      }
    }
  }
}