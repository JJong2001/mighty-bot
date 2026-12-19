package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.ai.bidding.BiddingHand;
import mighty.ai.planning.SuitFriendPlan;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class ReportedPreparationRegressionTest {

  @Test
  void preparedMightyRequestPreservesBothConnectedPoints() {
    var seen = CardParser.parseList("HA HK HQ HJ H9 H8 D3 CK CQ C5 S4 S5 S6");
    var bid = new Bid(17, Trump.HEART);
    var options = new DiscardPlanExplorer().explore(new DiscardView(new Seat(0), bid, seen), bid);
    var leads = options.stream().map(DiscardPlanExplorer.Candidate::plan)
        .filter(p -> p.contract().equals(bid) && p.friend()
            .equals(new CardFriend(CardParser.parse("SA"))))
        .filter(p -> Collections.disjoint(p.discarded(), CardParser.parseList("CK CQ C5")))
        .flatMap(p -> p.openingLead().stream()).map(Card::toCode).toList();
    assertTrue(leads.contains("C5"), leads::toString);
    assertTrue(leads.contains("CK"), leads::toString);
  }


  @Test
  void sideCoverDoesNotAlsoSweepTrumpsBelowAce() {
    var seen = CardParser.parseList("S7 SK D3 D5 D7 D9 DA C2 C7 CJ CQ CK JK");
    var bid = new Bid(15, Trump.DIAMOND);
    var options = new DiscardPlanExplorer().explore(new DiscardView(new Seat(0), bid, seen), bid);
    var plan = options.stream()
        .filter(c -> c.plan().contract().equals(new Bid(20, Trump.DIAMOND)))
        .filter(c -> c.purpose().route() == DiscardPlanExplorer.Route.LEAD_RUN)
        .findFirst().orElseThrow();
    assertTrue(plan.estimatedLosses() > 0);
    assertTrue(plan.residualRisk() > 0);
  }


  @Test
  void keepsIntermediateRaisesForComparison() {
    var award = new Bid(16, Trump.DIAMOND);
    assertEquals(List.of(16, 18, 19, 20),
        DiscardPlanExplorer.contracts(award, award, Trump.DIAMOND).stream().map(Bid::points)
            .toList());
    assertEquals(List.of(17, 18, 19, 20),
        DiscardPlanExplorer.contracts(award, award, Trump.NO_TRUMP).stream().map(Bid::points)
            .toList());
  }

  @Test
  void comparesBothSideWinnersWhenCallingJoker() {
    var hand = CardParser.parseList("SA DA DQ DJ D8 D5 D2 HA HK H4 CQ C7 C3");
    var bid = new Bid(17, Trump.NO_TRUMP);
    var plans = new DiscardPlanExplorer().explore(new DiscardView(new Seat(0), bid, hand), bid);
    var leads = plans.stream().map(DiscardPlanExplorer.Candidate::plan)
        .filter(p -> p.contract().equals(bid) && p.friend().equals(new CardFriend(Joker.INSTANCE)))
        .filter(p -> p.discarded().containsAll(CardParser.parseList("CQ C7 C3")))
        .flatMap(p -> p.openingLead().stream()).map(Card::toCode).toList();
    assertTrue(leads.containsAll(List.of("HA", "HK")));
  }

  @Test
  void structurallySupportsTheSeventeenSpadeRouteAfterAShortSideWinner() {
    var seen = CardParser.parseList("S5 S8 S9 S10 DK DA HK C3 C6 JK HA HJ S3");
    var bid = new Bid(15, Trump.SPADE);
    var options = new DiscardPlanExplorer().explore(new DiscardView(new Seat(0), bid, seen), bid);
    // The 17-spade line is the adjudicated route; neither its presence nor
    // a legal full bid requires the allocator to advertise or select 20.
    var route = new Bid(17, Trump.SPADE);
    var buried = CardParser.parseList("C3 C6 HJ");
    var kept = seen.stream().filter(c -> !buried.contains(c)).toList();
    assertTrue(mighty.game.bidding.ContractChangeRules.canChange(
        bid, bid, route, GamePhase.DISCARD));
    assertTrue(kept.contains(CardParser.parse("HK")));
    assertEquals(new CardFriend(CardParser.parse("SA")),
        SuitFriendPlan.choose(BiddingHand.from(kept), buried, Trump.SPADE)
            .orElseThrow().selection());
    assertTrue(options.stream().map(DiscardPlanExplorer.Candidate::plan)
        .anyMatch(p -> p.contract().equals(route)
            && p.friend().equals(new CardFriend(CardParser.parse("SA")))
            && p.openingLead().filter(CardParser.parse("HK")::equals).isPresent()
            && Set.copyOf(p.discarded()).equals(Set.copyOf(buried))),
        "Compare the taught 17-spade / Mighty-friend / heart-K route before pricing any full bid.");
    assertTrue(options.stream().anyMatch(c -> c.plan().contract().equals(bid)),
        "The awarded contract remains available for comparison.");
  }

  @Test
  void comparesSuitedDevelopmentWithoutRequiringTheFullContract() {
    var seen = CardParser.parseList("S5 S8 S9 S10 DK DA HK C3 C6 JK HA HJ S3");
    var awarded = new Bid(15, Trump.SPADE); // 원본 낙찰 미제공: 닷삽 낙찰을 가정합니다.
    var plan =
        new PreparationPlanner()
            .choose(new DiscardView(new Seat(0), awarded, seen), awarded, List.of(awarded));
    assertTrue(mighty.game.bidding.ContractChangeRules.canChange(
        awarded, awarded, plan.contract(), GamePhase.DISCARD));
    assertEquals(3, Set.copyOf(plan.discarded()).size());
    assertTrue(seen.containsAll(plan.discarded()));
    if (plan.friend() instanceof CardFriend named) {
      assertFalse(seen.stream().filter(c -> !plan.discarded().contains(c))
          .anyMatch(named.card()::equals), "The declarer cannot name their own card.");
    }
  }

  @Test
  void blindFifteenDiamondKeepsTheClubEntryAndDeclaresLegalResources() {
    var seen = CardParser.parseList("S7 SK D3 D5 D7 D9 DA C2 C7 CJ CQ CK JK");
    var awarded = new Bid(15, Trump.DIAMOND);
    var buried = CardParser.parseList("S7 CJ C2");
    var kept = seen.stream().filter(c -> !buried.contains(c)).toList();
    assertEquals(10, kept.size());
    assertTrue(kept.containsAll(CardParser.parseList("CK CQ C7 DA JK")));
    var plan = new PreparationPlanner().chooseSampled(
        new DiscardView(new Seat(0), awarded, seen), List.of(awarded));
    assertFalse(mighty.ai.evaluation.NoTrumpRebidRisk.requiresPreparedConfirmation(
        awarded, seen, plan), "A quick sample must not publish an unconfirmed fragile upgrade.");
  }

  @Test
  void blindSeventeenNoTrumpClubEntryIsAComparisonCandidateNotAMandatoryBid() {
    var own = CardParser.parseList("S4 S8 D3 D4 D5 D6 D9 DQ DK C10 CA JK H3");
    var bury = CardParser.parseList("C10 S4 S8");
    var award = new Bid(16, Trump.DIAMOND);
    var trial = new Bid(17, Trump.NO_TRUMP);
    assertTrue(DiscardPlanExplorer.contracts(award, award, Trump.NO_TRUMP).contains(trial));
    var kept = own.stream().filter(c -> !bury.contains(c)).toList();
    var diamonds = DiscardLine.analyze(Suit.DIAMOND, Trump.NO_TRUMP, kept, bury);
    assertEquals(7, diamonds.held().size());
    assertTrue(kept.containsAll(CardParser.parseList("CA D3 JK")));
  }
  @Test
  void independentSideSuitNamesDoNotDefineTheTrumpDevelopmentPlan() {
    for (String kept :
        List.of("S3 S5 S8 S9 S10 DK DA HA HK JK", "S3 S5 S8 S9 S10 DK DA CA CK JK")) {
      var plan =
          SuitFriendPlan.choose(
                  BiddingHand.from(CardParser.parseList(kept)), List.of(), Trump.SPADE)
              .orElseThrow();
      assertEquals(new CardFriend(CardParser.parse("SA")), plan.selection());
      assertEquals(Suit.SPADE, plan.openingSuit());
    }
  }

  @Test
  void missingSideRecoveryDoesNotCreateTheSameFullControlPlan() {
    var hand = BiddingHand.from(CardParser.parseList("S3 S5 S8 S9 S10 DK DA H4 HK JK"));
    assertTrue(SuitFriendPlan.choose(hand, List.of(), Trump.SPADE).isEmpty());
  }
}
