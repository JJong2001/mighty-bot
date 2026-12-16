package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.observation.DiscardView;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class LineExposureTest {
  @Test
  void longTrumpAlternativeSurvivesAlongsideVulnerableFifteenNoTrump() {
    var start = new Bid(15, Trump.NO_TRUMP);
    for (String suit : List.of("DQ DJ DT D7 D5 D2", "DQ D9 D8 D7 D5 D2")) {
      var cards = CardParser.parseList(suit + " SA HA H4 C6 C2 C4 H2");
      var choices = new DiscardPlanExplorer().explore(new DiscardView(new Seat(0), start, cards), start);
      assertTrue(choices.stream().anyMatch(c -> c.plan().contract().equals(start)));
      assertTrue(choices.stream().anyMatch(c -> c.plan().contract().equals(new Bid(17, Trump.DIAMOND))));
    }
  }

  @Test
  void gapsUnderTheKingDoNotRemoveTheChallenge() {
    var start = new Bid(16, Trump.DIAMOND);
    var cards = CardParser.parseList("DK D10 D9 D8 D7 D6 HA HK CA SA C2 C4 H2");
    var options = new DiscardPlanExplorer().explore(new DiscardView(new Seat(0), start, cards), start);
    for (int points : List.of(17, 20)) {
      assertTrue(options.stream().anyMatch(c -> c.plan().contract().equals(new Bid(points, Trump.NO_TRUMP))
          && c.plan().secondLead().filter(CardParser.parse("D6")::equals).isPresent()
          && c.estimatedLosses() == 1));
    }
    assertFalse(DiscardLine.analyze(Suit.DIAMOND, Trump.NO_TRUMP,
        CardParser.parseList("DK DQ DJ D8 D7 D6"), List.of()).exposedContinuation(2));
  }
}
