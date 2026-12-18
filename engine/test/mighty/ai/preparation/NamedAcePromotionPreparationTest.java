
package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Set;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.PublicContractHistory;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.model.*;

class NamedAcePromotionPreparationTest {
  private static final Seat SELF = new Seat(0);
  private static final Bid CURRENT = new Bid(16, Trump.NO_TRUMP);
  private static final Bid FULL = new Bid(20, Trump.NO_TRUMP);

  private static List<DiscardPlanExplorer.Candidate> routes(DiscardView view, boolean sampled) {
    var explorer = new DiscardPlanExplorer();
    return (sampled ? explorer.sampledCandidates(view, CURRENT) : explorer.explore(view, CURRENT))
        .stream().filter(c -> c.purpose().route() == DiscardPlanExplorer.Route.NAMED_ACE_PROMOTION).toList();
  }

  @org.junit.jupiter.api.Test void namedCallPreservesThreePromotedCardsAndPubliclySignalsTheOtherSuit() {
    var own = CardParser.parseList("CA DQ DJ CQ SA DK C9 S8 JK SJ");
    var kitty = CardParser.parseList("C4 C7 D8");
    var seen = new java.util.ArrayList<>(own);
    seen.addAll(kitty);
    var pool = DeckFactory.create().stream().filter(c -> !seen.contains(c)).toList();
    var round = PreparedRoundEvaluator.createRound(own, CURRENT, kitty, pool);
    round.takeKitty(SELF);
    var view = round.discardView(SELF);
    for (boolean sampled : new boolean[]{false, true}) {
      var plan = routes(view, sampled).stream().map(DiscardPlanExplorer.Candidate::plan)
          .filter(p -> p.friend().equals(new CardFriend(CardParser.parse("DA")))).findFirst().orElseThrow();
      assertEquals(FULL, plan.contract());
      assertEquals(Set.copyOf(CardParser.parseList("C4 S8 SJ")), Set.copyOf(plan.discarded()));
      assertEquals(CardParser.parse("D8"), plan.openingLead().orElseThrow());
      assertEquals(Suit.CLUB, plan.publicReturn().orElseThrow());
      assertEquals(List.of(new Bid(20, Trump.CLUB), FULL),
          PreparationDeclarations.discardDeclarations(view, CURRENT, List.of(CURRENT), plan));
      if (!sampled) {
        PreparedRoundEvaluator.resolvePreparation(round, plan);
        assertEquals(List.of(CURRENT, new Bid(20, Trump.CLUB), FULL), round.contractHistory());
        assertEquals(List.of(Suit.CLUB), PublicContractHistory.fullNoTrumpReturns(round.contractHistory()));
        assertEquals(plan.friend(), round.friendSelection().orElseThrow());
      }
    }
  }

  @org.junit.jupiter.api.Test void worksInAnotherSuitButNotWhenTheCallLeavesAnotherBlocker() {
    var hearts = new DiscardView(SELF, CURRENT, CardParser.parseList("CA CQ C9 C7 C4 HK HQ HJ H8 S8 SJ SA JK"));
    assertTrue(routes(hearts, false).stream().anyMatch(c ->
        c.plan().friend().equals(new CardFriend(CardParser.parse("HA")))));
    var gap = new DiscardView(SELF, CURRENT, CardParser.parseList("CA CQ C9 C7 C4 HK HJ H10 H8 S8 SJ SA JK"));
    assertFalse(routes(gap, false).stream().anyMatch(c ->
        c.plan().friend().equals(new CardFriend(CardParser.parse("HA")))));
  }
}
