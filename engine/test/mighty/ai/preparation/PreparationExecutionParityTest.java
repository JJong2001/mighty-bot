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
    assertEquals(CardParser.parseList("H3 H6 H7"), live.friendView(DECLARER).discardedCards());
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
