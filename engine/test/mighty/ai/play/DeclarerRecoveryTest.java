package mighty.ai.play;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.preparation.PreparationPlan;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class DeclarerRecoveryTest {
  @Test
  void keepsJokerForTheTrumpFightOnHeartReturn() {
    checkReturn(2, "H6");
  }

  @Test
  void keepsJokerForTheTrumpFightOnDiamondReturn() {
    checkReturn(5, "D9");
  }

  private void checkReturn(int index, String expected) {
    var own = CardParser.parseList("JK C10 C5 D8 C4 CJ H6 C2 H5 SK D2 SQ D9");
    var pool = new ArrayList<>(DeckFactory.create());
    pool.removeAll(own);
    Collections.shuffle(pool, new Random(1511008L * 101 + index));
    var self = new Seat(0);
    var award = new Bid(16, Trump.NO_TRUMP);
    var auction = new ArrayList<PublicBid>();
    auction.add(new PublicBid(new Seat(4), new BidOffer(new Bid(13, Trump.DIAMOND))));
    auction.add(new PublicBid(self, new BidOffer(award)));
    for (int i = 1; i <= 4; i++) auction.add(new PublicBid(new Seat(i), BidPass.INSTANCE));
    var round = PreparedRoundEvaluator.createRound(
        own.subList(0, 10), award, own.subList(10, 13), pool, auction);
    var contract = new Bid(17, Trump.CLUB);
    round.reviseContract(self, contract);
    round.takeKitty(self);
    PreparedRoundEvaluator.applyPreparation(round, new PreparationPlan(
        contract, CardParser.parseList("D2 D8 H5"), new CardFriend(CardParser.parse("SA")),
        "LEAD_RUN", Optional.of((StandardCard) CardParser.parse("SK"))));
    var service = RoundService.strategic();
    for (int i = 0; i < 7; i++) service.advance(round);
    assertEquals(self, round.currentView().self());
    assertEquals(expected, new RulePlayPolicy().choose(round.currentView()).card().toCode());
  }
}
