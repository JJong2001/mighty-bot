package mighty.ai.preparation;
import java.util.List;
import mighty.data.CardParser;
import mighty.game.observation.DiscardView;
import mighty.game.bidding.Bid;
import mighty.model.Trump;
public class B0904ExactFast {public static void main(String[] args){var planner=new PreparationPlanner();var bid=new Bid(17,Trump.NO_TRUMP);for(int i=0;i<B0904Probe.CASES.size();i++){var v=new DiscardView(B0904Probe.ME,bid,B0904Probe.seen(CardParser.parseList(B0904Probe.CASES.get(i))),B0904Probe.auction());long t=System.nanoTime();var p=planner.chooseSampledKeeping(v);System.out.println("EXACT "+i+" "+p+" ms="+(System.nanoTime()-t)/1000000);}}}
