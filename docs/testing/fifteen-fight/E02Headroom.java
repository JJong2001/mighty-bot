package mighty.ai.preparation;

import java.util.*;
import java.util.logging.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.game.round.ChipEvaluation;

/** E02 reference experiment only: remove the evaluator's comparison clock, not legality or risk checks. */
public final class E02Headroom {
  public static void main(String[] args) {
    var seats=java.util.stream.IntStream.range(0,5).mapToObj(mighty.game.Seat::new).toList();
    var balances=new LinkedHashMap<mighty.game.Seat,Integer>();
    seats.forEach(s->balances.put(s,40));
    var table=new ChipEvaluation.Table(seats,balances,0);
    var logger=Logger.getLogger("mighty.ai.contract");
    logger.setLevel(Level.FINE); logger.setUseParentHandlers(false);
    var handler=new Handler() {
      public void publish(LogRecord r){if(r.getMessage().startsWith("E02"))System.out.println(r.getMessage());}
      public void flush(){System.out.flush();}
      public void close(){}
    };
    handler.setLevel(Level.FINE); logger.addHandler(handler);
    System.setProperty(PreparationPlanner.JOINT_CONTRACT_PLANNING,"true");
    for (boolean d06:List.of(false,true)) {
      System.setProperty(PreparationPlanner.FRIEND_ENTRY_PLANNING,Boolean.toString(d06));
      var round=E01Trace.round(false);
      try(var ledger=ChipEvaluation.bind(table,seats.get(0))){
        var time=System.nanoTime();
        var planner=new PreparationPlanner(new PreparedRoundEvaluator(()->0L));
        var plan=planner.choose(round.discardView(seats.get(0)),round.contractHistory().get(0),round.contractHistory());
        var out=PreparedRoundEvaluator.resolvePreparation(round,plan);
        System.out.printf(Locale.ROOT,"HEADROOM\td06=%b\tms=%.3f\tcontract=%s\tfriend=%s\tdiscard=%s\topening=%s\tsecond=%s\texact=%b%n",
            d06,(System.nanoTime()-time)/1e6,round.contract(),out.friend(),out.discarded(),out.openingLead(),
            out.secondLead(),plan.exactFriend());
      }
    }
  }
}