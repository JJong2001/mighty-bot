package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import mighty.ai.evaluation.NoTrumpRebidRisk;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.play.RulePlayPolicy;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.PublicBid;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.game.trick.PublicPlay;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class NoTrumpTossCandidateTest {
  private static final Seat DECLARER = new Seat(0);
  private static final Seat FRIEND = new Seat(1);
  private static final Bid AWARD = new Bid(16, Trump.CLUB);
  private static final Bid NT = new Bid(17, Trump.NO_TRUMP);
  private static final String TOPS = "SA JK CA CK CQ CJ C10 H2 D7 D8 S7 H8 H9";
  private static final List<PublicBid> AUCTION = List.of(
      new PublicBid(FRIEND, new BidOffer(new Bid(15, Trump.HEART))),
      new PublicBid(DECLARER, new BidOffer(AWARD)));

  @Test void offersATossOnlyWithAnEstablishedMainAndPublicSideEvidence() {
    var all = candidates(TOPS, AUCTION);
    assertTrue(all.stream().anyMatch(p -> p.contract().equals(AWARD)));
    var plan = toss(all);
    assertEquals(new CardFriend(CardParser.parse("HA")), plan.friend());
    assertEquals(CardParser.parse("CA"), plan.openingLead().orElseThrow());
    assertTrue(plan.secondLead().isEmpty());
    assertEquals(mighty.model.Suit.CLUB, plan.lateTossMain().orElseThrow());
    assertTrue(NoTrumpRebidRisk.requiresPreparedConfirmation(AWARD, CardParser.parseList(TOPS), plan));
    assertTrue(candidates(TOPS, List.of()).stream().noneMatch(PreparationPlan::requestsNoTrumpToss));
    assertTrue(candidates("SA JK C2 C4 C5 C6 C8 H2 D7 D8 S7 H8 H9", AUCTION).stream()
        .noneMatch(PreparationPlan::requestsNoTrumpToss));
    assertTrue(candidates("SA JK CA CK CQ CJ C10 HA D7 D8 S7 H8 H9", AUCTION).stream()
        .noneMatch(PreparationPlan::requestsNoTrumpToss));
  }

  @Test void cashesTheOwnMainThenTheFriendContinuesItsOwnSuitInLiveAndTrialPlay() {
    var raw = CardParser.parseList(TOPS);
    var plan = toss(candidates(TOPS, AUCTION));
    var partner = new ArrayList<>(CardParser.parseList("HA HK HQ HJ H10 H3 C3 C4 S2 S3"));
    var remainder = new ArrayList<>(DeckFactory.create());
    remainder.removeAll(raw);
    remainder.removeAll(partner);
    var outside = new ArrayList<Card>(partner);
    outside.addAll(remainder);
    for (var trial : List.of(false, true)) {
      var round = PreparedRoundEvaluator.createRound(raw.subList(0,10), AWARD, raw.subList(10,13), outside, AUCTION);
      round.takeKitty(DECLARER);
      PreparedRoundEvaluator.applyPreparation(round, plan);
      var policy = new RulePlayPolicy();
      for (int i=0;i<45;i++) {
        var current = round.currentView();
        var action = trial ? policy.chooseForContractTrial(current) : policy.choose(current);
        round.play(new PublicPlay(current.self(),action));
      }
      var h = round.history();
      assertEquals(List.of("CA","CK","CQ","CJ","C10","JK","SA"), h.subList(0,7).stream()
          .map(t -> t.cards().get(0).action().card().toCode()).toList());
      assertTrue(h.get(7).cards().get(0).action().card().toCode().startsWith("H"));
      assertEquals(FRIEND,h.get(7).winner());
      assertEquals("HA",h.get(7).cards().get(1).action().card().toCode());
      assertEquals(FRIEND,h.get(8).leader());
      assertTrue(h.get(8).cards().get(0).action().card().toCode().startsWith("H"));
      assertTrue(h.subList(0,7).stream().allMatch(t -> t.winner().equals(DECLARER)));
      assertTrue(h.get(5).cards().get(0).action().card() == Joker.INSTANCE);
    }
  }

  @Test void fastAuctionRolloutCanPickTheSameTossAfterSeeingTheSampledKitty() {
    var seen = CardParser.parseList(TOPS);
    var planner = new PreparationPlanner();
    var quick = planner.chooseSampled(new DiscardView(DECLARER, AWARD, seen, AUCTION), List.of(AWARD));
    assertEquals(NT, quick.contract());
    assertTrue(quick.requestsNoTrumpToss());
    assertEquals(new CardFriend(CardParser.parse("HA")), quick.friend());
  }


  private static PreparationPlan toss(List<PreparationPlan> plans) {
    return plans.stream().filter(PreparationPlan::requestsNoTrumpToss)
        .filter(p -> p.contract().equals(NT)).findFirst()
        .orElseThrow(() -> new AssertionError("No eligible toss: "+plans));
  }

  private static List<PreparationPlan> candidates(String hand,List<PublicBid> auction) {
    var view = new DiscardView(DECLARER, AWARD, CardParser.parseList(hand), auction);
    return new DiscardPlanExplorer().explore(view, AWARD).stream()
        .map(DiscardPlanExplorer.Candidate::plan).toList();
  }
}
