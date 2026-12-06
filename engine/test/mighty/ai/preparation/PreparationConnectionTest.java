package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class PreparationConnectionTest {
  @Test
  void preservesTheBlockedLongSuitForItsCompletingFriend() {
    var bid = new Bid(16, Trump.NO_TRUMP);
    var hand = CardParser.parseList("S4 S7 S9 SQ SA D2 H6 H8 C2 C9 CJ CA JK");
    var plan =
        new PreparationPlanner().choose(new DiscardView(new Seat(0), bid, hand), bid, List.of(bid));
    assertEquals(Set.copyOf(CardParser.parseList("D2 H6 H8")), Set.copyOf(plan.discarded()));
    assertEquals(new CardFriend(CardParser.parse("SK")), plan.friend());
    assertEquals(bid, plan.contract());
  }

  @Test
  void swappingTheUnrelatedSideSuitsKeepsTheSameDevelopmentPurpose() {
    var bid = new Bid(16, Trump.NO_TRUMP);
    var hand = CardParser.parseList("S4 S7 S9 SQ SA H2 D6 D8 C2 C9 CJ CA JK");
    var plan =
        new PreparationPlanner().choose(new DiscardView(new Seat(0), bid, hand), bid, List.of(bid));
    assertEquals(Set.copyOf(CardParser.parseList("H2 D6 D8")), Set.copyOf(plan.discarded()));
    assertEquals(new CardFriend(CardParser.parse("SK")), plan.friend());
  }

  @Test
  void sideFriendRequestDoesNotBlockASeparateMainReturn() {
    var award = new Bid(15, Trump.HEART);
    var own = CardParser.parseList("S4 SA DA C2 C4 H6 H9 HQ HA JK");
    var kitty = CardParser.parseList("D4 HK CA");
    var pool = new ArrayList<>(DeckFactory.create());
    pool.removeAll(own);
    pool.removeAll(kitty);
    var round =
        PreparedRoundEvaluator.createRound(
            own, award, kitty, pool, List.of(new PublicBid(new Seat(0), new BidOffer(award))));
    round.takeKitty(new Seat(0));
    var service = RoundService.strategic();
    service.advance(round);
    service.advance(round);
    assertEquals(Trump.NO_TRUMP, round.contract().trump());
    assertTrue(Set.of(16, 17, 20).contains(round.contract().points()));
    assertTrue(
        round.friendSelection().orElseThrow() == mighty.game.friend.SpecialFriend.NONE
            || round
                .friendSelection()
                .orElseThrow()
                .equals(new CardFriend(CardParser.parse("DK"))));
    assertEquals(
        CardParser.parse("D4"),
        new mighty.ai.play.RulePlayPolicy().choose(round.currentView()).card());
  }
}
