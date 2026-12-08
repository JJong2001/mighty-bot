package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.PublicBid;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.DiscardView;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class FirstFriendPromotionTest {
  private static final Bid CONTRACT = new Bid(16, Trump.SPADE);
  private static final Seat DECLARER = new Seat(0);
  private static final List<PublicBid> AUCTION = List.of(
      new PublicBid(new Seat(4), new BidOffer(new Bid(15, Trump.HEART))),
      new PublicBid(DECLARER, new BidOffer(CONTRACT)),
      new PublicBid(new Seat(1), BidPass.INSTANCE), new PublicBid(new Seat(2), BidPass.INSTANCE),
      new PublicBid(new Seat(3), BidPass.INSTANCE), new PublicBid(new Seat(4), BidPass.INSTANCE));

  @Test
  void actualPreparationKeepsThePromotionCardsAndLeadsTheComparedOpening() {
    var own = CardParser.parseList("S2 S4 S6 S8 SQ D5 DQ DA JK H9");
    var kitty = CardParser.parseList("C3 C4 CJ");
    var outside = DeckFactory.create().stream()
        .filter(card -> !own.contains(card) && !kitty.contains(card)).toList();
    var round = PreparedRoundEvaluator.createRound(own, CONTRACT, kitty, outside, AUCTION);
    round.takeKitty(DECLARER);

    var service = RoundService.strategic();
    service.advance(round);
    assertFalse(round.friendView(DECLARER).discardedCards().contains(CardParser.parse("DQ")));
    assertTrue(round.friendView(DECLARER).hand().contains(CardParser.parse("D5")));
    service.advance(round);
    assertEquals(SpecialFriend.FIRST_TRICK, round.friendSelection().orElseThrow());
    service.advance(round);
    assertEquals(CardParser.parse("D5"), round.currentView().trick().get(0).action().card());
  }

  @Test
  void noPromotionOpeningWhenTwoOutsideHonorsStillBlockTheSide() {
    var seen = CardParser.parseList("S2 S4 S6 S8 SQ D5 DJ DA JK H9 C3 C4 CJ");
    var view = new DiscardView(DECLARER, CONTRACT, seen, AUCTION);
    var plan = new PreparationPlanner().choose(view, CONTRACT, List.of(CONTRACT));
    assertTrue(plan.openingLead().isEmpty());
  }
}
