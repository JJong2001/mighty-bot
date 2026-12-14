package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.data.CardParser;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class SampledLineRiskTest {
  @Test
  void auctionPreparationUsesSideEntriesWithoutReadingHiddenHands() {
    var nt = new Bid(15, Trump.NO_TRUMP);
    var kitty = CardParser.parseList("C2 C4 H2");
    var diamonds = new Bid(17, Trump.DIAMOND);
    for (String line : List.of("DQ DJ DT D7 D5 D2", "DQ D9 D8 D7 D5 D2")) {
      for (boolean insured : List.of(true, false)) {
        var hand = CardParser.parseList(line + (insured ? " SA HA HK CA" : " SA HA H4 C6"));
        var before = BidExpectedScoreEvaluator.sampledBeforeKitty(hand, nt);
        assertEquals(nt, before);
        var rest = new ArrayList<>(DeckFactory.create());
        rest.removeAll(hand);
        rest.removeAll(kitty);
        for (int seed = 0; seed < 3; seed++) {
          Collections.shuffle(rest, new Random(seed));
          var round = PreparedRoundEvaluator.createRound(hand, nt, kitty, rest);
          var plan = BidExpectedScoreEvaluator.sampledPreparation(round, nt, before);
          assertEquals(insured ? nt : diamonds, plan.contract());
          PreparedRoundEvaluator.applyPreparation(round, plan);
          assertEquals(plan.contract(), round.contract());
        }
      }
    }
  }
}
