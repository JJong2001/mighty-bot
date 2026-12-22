package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.ArrayList;
import java.util.List;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.play.RulePlayPolicy;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.PublicBid;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.round.RoundState;
import mighty.model.Card;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PreparationExecutionParityTest {
  private static final Seat DECLARER = new Seat(0);
  private static final Bid FIFTEEN = new Bid(15, Trump.NO_TRUMP);
  private static final Bid FULL = new Bid(20, Trump.NO_TRUMP);
  private static final String HAND = "S4 S6 S9 SJ SK SA C7 CK H3 H6 H7 HA JK";
  private final PreparationPlanner planner = new PreparationPlanner();

  @Test
  void rejectsTheUnapprovedFullRouteWhenTheOldDiscardIsAlreadyFixed() {
    var live = dealt(HAND, FIFTEEN);
    live.discard(DECLARER, CardParser.parseList("C7 CK H3"));
    assertNotEquals(
        FULL, planner.finalContract(live.friendView(DECLARER), FIFTEEN, live.contractHistory()));
  }

  @Test
  void keepsTheEvaluatedSideEntryAndPromotesItsKingBeforeTheMainReturn() {
    var live = dealt(HAND, FIFTEEN);
    var service = RoundService.strategic();
    service.advance(live);
    var discarded = live.friendView(DECLARER).discardedCards();
    assertEquals(3, discarded.size());
    assertEquals(java.util.Set.copyOf(CardParser.parseList("H3 H6 H7")), java.util.Set.copyOf(discarded));
    assertEquals(List.of(FIFTEEN, new Bid(20, Trump.SPADE), FULL), live.contractHistory());
    service.advance(live);
    assertEquals(new CardFriend(CardParser.parse("CA")), live.friendSelection().orElseThrow());
    assertEquals(CardParser.parse("C7"), new RulePlayPolicy().choose(live.currentView()).card());
  }

  @ParameterizedTest
  @CsvSource({
    "S4 S6 S9 SJ SK SA C7 CK H3 H6 H7 HA JK, 15, NO_TRUMP",
    "S4 S6 S9 SJ SK SA C7 CK H3 H6 H7 HA JK, 20, NO_TRUMP",
    "S4 S6 S9 SJ SK SA C7 CK H3 H6 H7 HA JK, 16, SPADE",
    "SA SJ S8 S3 DJ D5 D4 D2 H10 C4 D3 H2 C2, 16, DIAMOND"
  })
  void replayUsesTheLiveContractHistoryFriendAndFirstCard(String cards, int points, Trump trump) {
    var award = new Bid(points, trump);
    var live = dealt(cards, award);
    var sampled = dealt(cards, award);
    var replay = dealt(cards, award);
    var history = sampled.contractHistory();
    var plan = planner.choose(sampled.discardView(DECLARER), award, history);
    var resolved = PreparedRoundEvaluator.resolvePreparation(sampled, plan);
    PreparedRoundEvaluator.applyPreparation(replay, resolved);

    var service = RoundService.strategic();
    service.advance(live);
    assertEquals(live.friendView(DECLARER).discardedCards(), resolved.discarded());
    service.advance(live);
    assertEquals(plan.contract(), live.contract());
    assertEquals(live.contractHistory(), replay.contractHistory());
    assertEquals(live.friendSelection(), replay.friendSelection());
    var opening = new RulePlayPolicy().choose(replay.currentView());
    service.advance(live);
    assertEquals(live.currentTrick().get(0).action(), opening);
  }


  @Test
  void auctionSamplerExecutesTheSameLowJokerOpeningRuleAsLivePreparation() {
    var award = new Bid(16, Trump.HEART);
    String cards = "SA S8 HA HK H8 H4 D5 DK DQ C6 S2 C2 D2";
    var live = dealt(cards, award);
    var simulated = dealt(cards, award);
    var history = simulated.contractHistory();
    var view = simulated.discardView(DECLARER);
    var raw = new DiscardPlanExplorer().sampled(view, award);
    var sampled = planner.chooseSampled(view, history);
    assertEquals(raw.contract(), sampled.contract());
    assertEquals(raw.discarded(), sampled.discarded());
    assertEquals(PromotionFriendComparison.preferLowOpening(view, raw), sampled);
    PreparedRoundEvaluator.applyPreparation(simulated, sampled);
    var liveService = RoundService.strategic();
    liveService.advance(live);
    liveService.advance(live);
    liveService.advance(live);
    var opening = new RulePlayPolicy().chooseForContractTrial(simulated.currentView());
    assertEquals(new CardFriend(CardParser.parse("JK")), simulated.friendSelection().orElseThrow());
    assertEquals(new CardFriend(CardParser.parse("JK")), live.friendSelection().orElseThrow());
    assertEquals(live.currentTrick().get(0).action(), opening);
    assertEquals(CardParser.parse("D2"), opening.card());
  }

  @Test
  void eligibleSampledAndNestedPreparationShareTheSameFallback() {
    var bid = new Bid(16, Trump.HEART);
    var round = dealt("SA S8 HA HK H8 H4 D5 DK DQ C6 S2 C2 D2", bid);
    var view = round.discardView(DECLARER);
    var seats = java.util.stream.IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var balances = new java.util.HashMap<Seat, Integer>();
    seats.forEach(s -> balances.put(s, 40));
    try (var ledger = mighty.game.round.ChipEvaluation.bind(
            new mighty.game.round.ChipEvaluation.Table(seats, balances, 0), DECLARER);
         var nested = mighty.game.round.ChipEvaluation.synthetic()) {
      assertEquals(planner.chooseSampled(view, round.contractHistory()),
          planner.choose(view, bid, round.contractHistory()));
    }
  }

  @Test
  void auctionSamplerReplacesAnExposedSideAceWithoutChangingBidOrDiscard() {
    var bid = new Bid(16, Trump.HEART);
    var round = dealt("C9 C2 C5 D6 H10 H8 DA D5 C8 H7 C7 DQ SA", bid);
    var view = round.discardView(DECLARER);
    var previous = new DiscardPlanExplorer().sampled(view, bid);
    var revised = planner.chooseSampled(view, round.contractHistory());
    assertEquals(CardParser.parse("DA"), previous.openingLead().orElseThrow());
    assertEquals(previous.contract(), revised.contract());
    assertEquals(previous.discarded(), revised.discarded());
    assertEquals(new CardFriend(CardParser.parse("JK")), revised.friend());
    assertEquals(CardParser.parse("D5"), revised.openingLead().orElseThrow());
    PreparedRoundEvaluator.applyPreparation(round, revised);
    assertEquals(CardParser.parse("D5"), new RulePlayPolicy().chooseForContractTrial(round.currentView()).card());
  }

  private static RoundState dealt(String cards, Bid award) {
    List<Card> seen = CardParser.parseList(cards);
    var pool = new ArrayList<>(DeckFactory.create());
    pool.removeAll(seen);
    var round =
        PreparedRoundEvaluator.createRound(
            seen.subList(0, 10), award, seen.subList(10, 13), pool,
            List.of(new PublicBid(DECLARER, new BidOffer(award))));
    round.takeKitty(DECLARER);
    return round;
  }
}
