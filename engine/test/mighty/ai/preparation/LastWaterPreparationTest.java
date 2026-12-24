package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.model.Trump;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LastWaterPreparationTest {
  @ParameterizedTest
  @ValueSource(strings = {"C", "H"})
  void namedEntryWithOneUncertainWinnerSurvivesBothSearches(String main) {
    var side = main.equals("C") ? "H" : "C";
    var hand = CardParser.parseList("SA S7 D2 DK M3 M4 MQ MK MA JK X3 X4 XQ"
        .replace("M", main).replace("X", side));
    var bid = new Bid(20, Trump.NO_TRUMP);
    var view = new DiscardView(new Seat(0), bid, hand);
    var planner = new PreparationPlanner();
    for (var plan : List.of(planner.choose(view), planner.chooseSampled(view, List.of(bid)))) {
      assertEquals(Set.copyOf(CardParser.parseList("X3 X4 XQ".replace("X", side))),
          Set.copyOf(plan.discarded()));
      assertEquals(new CardFriend(CardParser.parse("DA")), plan.friend());
      assertEquals(CardParser.parse("D2"), plan.openingLead().orElseThrow());
      assertEquals(bid, plan.contract());
    }
  }
}
