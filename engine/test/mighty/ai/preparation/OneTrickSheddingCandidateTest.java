package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.ai.evaluation.NoTrumpRebidRisk;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.model.Joker;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class OneTrickSheddingCandidateTest {
  @Test void sampledKeepsMainMightyAndUsesSideAce() {
    var current = new Bid(16, Trump.NO_TRUMP);
    var view = new DiscardView(new Seat(0), current,
        CardParser.parseList("SK H9 SJ S9 SQ C6 SA CA S6 S10 HJ DJ D4"));
    var plan = new PreparationPlanner().chooseSampled(view, List.of(current));
    assertEquals(current, plan.contract());
    assertEquals(new CardFriend(Joker.INSTANCE), plan.friend());
    assertEquals(3, plan.discarded().size());
    assertTrue(plan.discarded().containsAll(CardParser.parseList("D4 DJ HJ")));
    assertEquals(CardParser.parse("CA"), plan.openingLead().orElseThrow());
    assertEquals(CardParser.parse("S6"), plan.secondLead().orElseThrow());
    assertFalse(plan.requestsOneTrickShedding());
  }

  private static final String STRONG = "SA CA CK CQ CJ C10 H2 DA DQ D4 S7 H9 H8";

  @Test void addsTheOneTrickLineAtDifferentLegalContractsWithoutReplacingTheSuitedFallback() {
    for (var points : List.of(16, 18)) {
      var current = new Bid(points, Trump.CLUB);
      var view = new DiscardView(new Seat(0), current, CardParser.parseList(STRONG));
      var plans = plans(view);
      assertTrue(plans.stream().anyMatch(plan -> plan.contract().equals(current)));
      var next = new Bid(points + 1, Trump.NO_TRUMP);
      var line = plans.stream().filter(PreparationPlan::requestsOneTrickShedding)
          .filter(p -> p.contract().equals(next))
          .filter(p -> p.secondLead().orElseThrow().equals(CardParser.parse("H2"))).findFirst().orElseThrow();
      assertEquals(new CardFriend(Joker.INSTANCE), line.friend());
      assertEquals(CardParser.parse("SA"), line.openingLead().orElseThrow());
      assertTrue(NoTrumpRebidRisk.requiresPreparedConfirmation(current, view.hand(), line));
      var retained = view.hand().stream().filter(c -> !line.discarded().contains(c)).toList();
      assertEquals(1L, retained.stream().filter(c -> c.toCode().startsWith("H")).count());
      assertFalse(line.discarded().contains(CardParser.parse("H2")));
    }
  }

  @Test void doesNotPriceFriendHelpAsRescueForABrokenMainOrOwnedJoker() {
    var current = new Bid(16, Trump.CLUB);
    for (var hand : List.of("SA C6 C5 C4 C3 C2 H2 DA DQ D4 S7 H9 H8",
                            "SA CA CK CQ CJ C10 H2 JK DQ D4 S7 H9 H8")) {
      var view = new DiscardView(new Seat(0), current, CardParser.parseList(hand));
      assertTrue(plans(view).stream().noneMatch(PreparationPlan::requestsOneTrickShedding));
    }
  }

  @Test void preparedCandidateExecutesTheFirstThreeTricksOnACompleteLegalDeal() {
    var seen = CardParser.parseList(STRONG);
    var current = new Bid(16, Trump.CLUB);
    var declarer = new Seat(0);
    var view = new DiscardView(declarer, current, seen);
    var candidate = plans(view).stream().filter(PreparationPlan::requestsOneTrickShedding)
        .filter(p -> p.contract().equals(new Bid(17, Trump.NO_TRUMP)))
        .filter(p -> p.secondLead().orElseThrow().equals(CardParser.parse("H2")))
        .findFirst().orElseThrow();
    var oppositionAndFriend = CardParser.parseList(
        "HJ S2 S6 SJ D3 D8 DK C5 C8 C9 JK HA H4 S3 S8 SQ D5 D9 C2 C6 "
        + "HK HQ H10 S4 S9 SK D6 D10 C3 C7 H3 H5 H6 H7 S5 S10 D2 D7 DJ C4");
    var round = mighty.ai.evaluation.PreparedRoundEvaluator.createRound(
        seen.subList(0, 10), current, seen.subList(10, 13), oppositionAndFriend);
    round.takeKitty(declarer);
    mighty.ai.evaluation.PreparedRoundEvaluator.applyPreparation(round, candidate);
    var policy = new mighty.ai.play.RulePlayPolicy();
    for (int i = 0; i < 15; i++) {
      var pos = round.currentView();
      round.play(new mighty.game.trick.PublicPlay(pos.self(), policy.choose(pos)));
    }
    var history = round.history();
    assertEquals(CardParser.parse("SA"), history.get(0).cards().get(0).action().card());
    assertEquals(CardParser.parse("H2"), history.get(1).cards().get(0).action().card());
    assertEquals(Joker.INSTANCE, history.get(1).cards().get(2).action().card());
    assertEquals(CardParser.parse("HA"), history.get(2).cards().get(0).action().card());
    assertEquals(CardParser.parse("S7"), history.get(2).cards().get(3).action().card());
    assertEquals(new Seat(2), history.get(2).winner());
  }


  private static List<PreparationPlan> plans(DiscardView view) {
    return new DiscardPlanExplorer().explore(view, view.contract()).stream()
        .map(DiscardPlanExplorer.Candidate::plan).toList();
  }
}
