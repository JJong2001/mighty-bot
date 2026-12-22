package mighty.ai.preparation;
import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.game.bidding.Bid;
import mighty.game.observation.DiscardView;

public final class P35Plan {
  public record Pick(PreparationPlan plan,int s,int d){}
  public static int[] count(DiscardView v) {
    var inv=new DiscardPlanExplorer().sampledCandidates(v,v.contract());
    return new int[]{(int)inv.stream().filter(NoTrumpFriendRecovery::isCandidate).count(),(int)inv.stream().filter(NoTrumpNamedAceAlternatives::isCandidate).count()};
  }
  public static Pick choose(DiscardView v,Bid award,List<Bid> hist) {
    var counts=count(v);
    var p=new PreparationPlanner(PreparedRoundEvaluator.withResearchClock(()->0L)).chooseSampledConfirmed(v,hist);
    return new Pick(p,counts[0],counts[1]);
  }
}
