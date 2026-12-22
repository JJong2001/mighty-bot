package mighty.ai.play;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import java.util.stream.IntStream;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.round.RoundState;
import mighty.game.rule.Rules;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class HonorPressureTest {
  private static RoundState prepare(int seed, int seat, Bid bid, String buried, String lead) {
    var deck = new ArrayList<>(DeckFactory.create());
    Collections.shuffle(deck, new Random(seed));
    var seats = IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, seats), Set.copyOf(seats));
    var hands = new HashMap<Seat, List<Card>>();
    for (int i = 0; i < 5; i++) hands.put(seats.get(i), List.copyOf(deck.subList(i*10, i*10+10)));
    var self = seats.get(seat);
    var round = RoundState.start(order, new BiddingResult(self, bid), hands, deck.subList(50, 53));
    round.takeKitty(self);
    round.discard(self, CardParser.parseList(buried));
    round.chooseFriend(self, new CardFriend(Rules.mighty(bid.trump())));
    round.planOpeningLead(self, (StandardCard) CardParser.parseList(lead).get(0));
    return round;
  }

  @Test
  void voidFriendDoesNotCoverTheOpeningKingBeforeTheAceAppears() {
    var round = prepare(1215009, 0, new Bid(17, Trump.NO_TRUMP), "C5 C8 S5", "HK");
    var service = RoundService.strategic();
    service.advance(round);
    assertEquals("HK", round.currentTrick().get(0).action().card().toCode());
    var hand = round.currentView().hand();
    assertTrue(hand.contains(Rules.mighty(Trump.NO_TRUMP)));
    assertTrue(hand.stream().noneMatch(c -> c instanceof StandardCard s && s.suit() == Suit.HEART));
    assertNotEquals("SA", new RulePlayPolicy().chooseForContractTrial(round.currentView()).card().toCode());
    service.advance(round);
    assertNotEquals("SA", round.currentTrick().get(1).action().card().toCode());
  }

  @Test
  void queenFollowsKingWhenAceWasWithheld() {
    var round = prepare(1215006, 3, new Bid(16, Trump.CLUB), "D2 H2 H8", "HA");
    var service = RoundService.strategic();
    for (int i = 0; i < 5; i++) service.advance(round);
    round.play(new mighty.game.trick.PublicPlay(new Seat(3), new mighty.game.action.StandardPlay(
        (StandardCard) CardParser.parseList("CK").get(0), false)));
    for (int i = 0; i < 4; i++) service.advance(round);
    assertEquals(new Seat(3), round.currentSeat().orElseThrow());
    assertTrue(round.history().get(1).cards().stream()
        .noneMatch(p -> p.action().card().toCode().equals("CA")));
    assertEquals("CQ", new RulePlayPolicy().chooseForContractTrial(round.currentView()).card().toCode());
    service.advance(round);
    assertEquals("CQ", round.currentTrick().get(0).action().card().toCode());
  }
}
