package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.ArrayList;
import java.util.Collections;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.play.RulePlayPolicy;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.PublicBid;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.game.round.RoundState;
import mighty.game.trick.PublicPlay;
import mighty.model.StandardCard;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class NoTrumpSideAcePreparationTest {
  private static final Seat DECLARER = new Seat(0);
  private static final Bid CONTRACT = new Bid(17, Trump.NO_TRUMP);
  private static final List<PublicBid> AUCTION = List.of(new PublicBid(DECLARER, new BidOffer(CONTRACT)),
      new PublicBid(new Seat(1), BidPass.INSTANCE), new PublicBid(new Seat(2), BidPass.INSTANCE),
      new PublicBid(new Seat(3), BidPass.INSTANCE), new PublicBid(new Seat(4), BidPass.INSTANCE));

  @Test
  void selectedPreparationCashesTheSideAceThenFindsTheDesignatedFriend() {
    var round = round();
    var service = RoundService.strategic();
    service.advance(round);
    assertTrue(round.friendView(DECLARER).discardedCards().containsAll(CardParser.parseList("C7 C9")));
    assertTrue(round.friendView(DECLARER).hand().containsAll(CardParser.parseList("HA D2 DK SA JK")));
    service.advance(round);
    assertEquals(new CardFriend(CardParser.parse("DA")), round.friendSelection().orElseThrow());
    for (int i = 0; i < 5; i++) service.advance(round);
    assertEquals(CardParser.parse("HA"), round.history().get(0).cards().get(0).action().card());
    assertEquals(DECLARER, round.history().get(0).winner());
    service.advance(round);
    assertEquals(CardParser.parse("D2"), round.currentView().trick().get(0).action().card());
  }

  @Test
  void manuallyChangingTheFirstLeadCancelsThePreparedSecondLead() {
    var round = round();
    var service = RoundService.strategic();
    service.advance(round);
    service.advance(round);
    round.play(new PublicPlay(DECLARER, new StandardPlay((StandardCard) CardParser.parse("SA"), false)));
    for (int i = 1; i < 5; i++) service.advance(round);
    var decision = new RulePlayPolicy().recommend(round.currentView());
    assertFalse(decision.reason().contains("사이드 A로 확보한 선에서 준비한 문양"));
  }

  @Test
  void rearrangingTheSameThirteenCardsDoesNotChangeThePreparedPlan() {
    var cards = CardParser.parseList("D2 D7 D10 DJ DK HA H9 C7 C9 S7 S9 SA JK");
    var reversed = new ArrayList<>(cards);
    Collections.reverse(reversed);
    var planner = new PreparationPlanner();
    var normal = planner.choose(new DiscardView(DECLARER, CONTRACT, cards, AUCTION));
    var rearranged = planner.choose(new DiscardView(DECLARER, CONTRACT, reversed, AUCTION));
    assertEquals(normal, rearranged);
  }

  private static RoundState round() {
    var own = CardParser.parseList("D2 D7 D10 DJ DK HA S7 S9 SA JK");
    var kitty = CardParser.parseList("H9 C7 C9");
    var outside = DeckFactory.create().stream()
        .filter(card -> !own.contains(card) && !kitty.contains(card)).toList();
    var round = PreparedRoundEvaluator.createRound(own, CONTRACT, kitty, outside, AUCTION);
    round.takeKitty(DECLARER);
    return round;
  }
}
