package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.observation.DiscardView;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class OperationalBurialAlternativesTest {
  @Test void retainsDifferentSideControlWithoutReplacingOrdinaryWinner() {
    var key="mighty.experimental.noTrumpNamedAcePromotion";
    var previous=System.getProperty(key);
    try {
      System.setProperty(key,"true");
      var bid=new Bid(16,Trump.NO_TRUMP);
      var self=new Seat(0);
      var view=new DiscardView(self,bid,CardParser.parseList("SJ CQ DA JK C9 HK H4 C4 SA C8 C10 D8 CJ"),
          List.of(new PublicBid(new Seat(1),new BidOffer(new Bid(16,Trump.DIAMOND))),
              new PublicBid(self,new BidOffer(bid))));
      var explorer=new DiscardPlanExplorer();
      var ordinary=explorer.explore(view,bid);
      var pair=new ArrayList<DiscardPlanExplorer.Candidate>();
      assertEquals(ordinary,explorer.exploreWithBurials(view,bid,pair));
      assertEquals(2,pair.size());
      assertEquals(pair.get(0).purpose(),pair.get(1).purpose());
      assertEquals(pair.get(0).plan().openingLead(),pair.get(1).plan().openingLead());
      assertEquals(pair.get(0).plan().secondLead(),pair.get(1).plan().secondLead());
      assertEquals(pair.get(0).estimatedLosses(),pair.get(1).estimatedLosses());
      assertEquals(pair.get(0).recoveryTops(),pair.get(1).recoveryTops());
      assertTrue(pair.get(0).plan().discarded().contains(CardParser.parse("HK")));
      assertFalse(pair.get(1).plan().discarded().contains(CardParser.parse("HK")));
      assertTrue(pair.get(1).plan().discarded().contains(CardParser.parse("D8")));
      assertTrue(JointContractPlanning.representatives(view,List.of(bid),ordinary.stream()
          .map(DiscardPlanExplorer.Candidate::plan).toList(),pair.stream().map(DiscardPlanExplorer.Candidate::plan).toList())
          .containsAll(pair.stream().map(DiscardPlanExplorer.Candidate::plan).toList()));
    } finally {
      if(previous==null)System.clearProperty(key);else System.setProperty(key,previous);
    }
  }
}