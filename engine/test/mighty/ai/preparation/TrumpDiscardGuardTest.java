package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.observation.DiscardView;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class TrumpDiscardGuardTest {
  @Test
  void keepsSevenSpadesAcrossOrdinaryAndSampledPlans() {
    var bid = new Bid(17, Trump.SPADE);
    var view = new DiscardView(new Seat(0), bid,
        CardParser.parseList("C8 D3 DA S10 S4 SQ SJ S8 CQ S2 S6 H3 C2"));
    var explorer = new DiscardPlanExplorer();
    for (var plans : List.of(explorer.explore(view, bid), explorer.sampledCandidates(view, bid))) {
      var suited = plans.stream().map(DiscardPlanExplorer.Candidate::plan)
          .filter(plan -> plan.contract().equals(bid)).toList();
      assertFalse(suited.isEmpty());
      for (var plan : suited)
        assertTrue(CardParser.parseList("C8 D3 CQ H3 C2").containsAll(plan.discarded()), plan::toString);
    }
  }

  @Test
  void preservesMightyButDoesNotKeepNineInsteadOfAnEleventhHeart() {
    var bid = new Bid(15, Trump.HEART);
    var view = new DiscardView(new Seat(0), bid,
        CardParser.parseList("H2 H9 S9 H7 H10 H6 HQ H8 HJ SA H5 HK H3"));
    var plans = new DiscardPlanExplorer().candidatesForContract(view, bid, bid);
    assertFalse(plans.isEmpty());
    for (var plan : plans) {
      var discard = plan.plan().discarded();
      assertTrue(discard.contains(CardParser.parse("S9")));
      assertFalse(discard.contains(CardParser.parse("SA")));
    }
  }

  @Test
  void standaloneKeepsTrumpWhenThreeSideDiscardsExist() {
    var view = new DiscardView(new Seat(0), new Bid(15, Trump.CLUB),
        CardParser.parseList("C4 CQ D10 C6 S9 D3 D8 C10 C2 D6 JK D5 D2"));
    var discard = new RuleDiscardPolicy().choose(view);
    assertEquals(3, discard.size());
    assertTrue(CardParser.parseList("D10 S9 D3 D8 D6 D5 D2").containsAll(discard));
  }
}
