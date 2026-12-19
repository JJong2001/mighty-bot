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
    assertLongSpadeConnection("S4 S7 S9 SQ SA D2 H6 H8 C2 C9 CJ CA JK", "D2 H6 H8");
  }

  @Test
  void swappingTheUnrelatedSideSuitsKeepsTheSameDevelopmentPurpose() {
    assertLongSpadeConnection("S4 S7 S9 SQ SA H2 D6 D8 C2 C9 CJ CA JK", "H2 D6 D8");
  }

  private static void assertLongSpadeConnection(String cards, String buried) {
    var bid = new Bid(16, Trump.NO_TRUMP);
    var hand = CardParser.parseList(cards);
    var view = new DiscardView(new Seat(0), bid, hand);
    var expectedFriend = new CardFriend(CardParser.parse("SK"));
    var expectedBurial = Set.copyOf(CardParser.parseList(buried));
    var candidates = new DiscardPlanExplorer().explore(view, bid).stream()
        .map(DiscardPlanExplorer.Candidate::plan)
        .filter(p -> p.contract().equals(bid) && p.friend().equals(expectedFriend))
        .toList();
    var plan = new PreparationPlanner().choose(view, bid, List.of(bid));
    assertTrue(candidates.stream().anyMatch(p -> Set.copyOf(p.discarded()).equals(expectedBurial)),
        () -> "The long-spade route needs the named king and all five spades plus the separate club entry; actual="
            + plan + "; generated named-king routes=" + candidates);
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
