package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.ai.evaluation.MainSuitRisk;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.TrickNumber;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.*;
import mighty.game.round.RoundResult;
import mighty.game.trick.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class MainSuitRiskTest {
  private final List<Seat> seats = AuctionDisguiseReplay.SEATS;

  private RoundResult result(Trump trump, int points) {
    return new RoundResult(seats.get(0), new Bid(15, trump), Optional.of(seats.get(4)),
        Map.of(seats.get(0), points, seats.get(1), 20 - points, seats.get(2), 0,
            seats.get(3), 0, seats.get(4), 0), 0);
  }

  private PublicTrick trick(int n, int winner, String codes) {
    var plays = new ArrayList<PublicPlay>();
    var cards = CardParser.parseList(codes);
    for (int i = 0; i < 5; i++)
      plays.add(new PublicPlay(seats.get(i), new StandardPlay((StandardCard) cards.get(i), false)));
    return new PublicTrick(new TrickNumber(n), plays, seats.get(winner));
  }

  @Test void distinguishesSideLossFromRepeatedTrumpLoss() {
    var tricks = List.of(trick(1, 1, "H2 HA H4 H5 H6"),
        trick(2, 1, "D5 DA D6 D2 D4"), trick(3, 2, "DQ DJ DK D3 D7"));
    assertTrue(MainSuitRisk.collapsed(result(Trump.DIAMOND, 5), tricks));
    assertFalse(MainSuitRisk.collapsed(result(Trump.HEART, 5), tricks));
    assertFalse(MainSuitRisk.collapsed(result(Trump.DIAMOND, 15), tricks));
    assertFalse(MainSuitRisk.collapsed(result(Trump.DIAMOND, 5), tricks.subList(1, 3)));
  }

  @Test void noTrumpCountsOnlyTheLongSuitAndResetsOnFriendWin() {
    var tricks = new ArrayList<PublicTrick>();
    for (int i = 0; i < 10; i++) {
      var cards = new ArrayList<PublicPlay>();
      for (int j = 0; j < 5; j++) {
        int index = 5 * i + j;
        cards.add(new PublicPlay(seats.get(j), new StandardPlay(new StandardCard(
            Suit.values()[index / 13], Rank.values()[index % 13]), false)));
      }
      tricks.add(new PublicTrick(new TrickNumber(i + 1), cards, seats.get(i < 3 ? 3 : 4)));
    }
    assertTrue(MainSuitRisk.collapsed(result(Trump.NO_TRUMP, 4), tricks));
    tricks.set(1, new PublicTrick(new TrickNumber(2), tricks.get(1).cards(), seats.get(4)));
    assertFalse(MainSuitRisk.collapsed(result(Trump.NO_TRUMP, 4), tricks));
  }

  @Test void oneCollapseRequiresGainsOutsideTheLargestWin() {
    var pass = new ContestedSuitAuction.Estimate();
    var bid = new ContestedSuitAuction.Estimate();
    var offer = new BidOffer(new Bid(16, Trump.NO_TRUMP));
    var hand = BiddingHand.from(CardParser.parseList("SA SK SJ S3 CA CK C7 HA H3 JK"));
    var totals = Map.<BiddingAction, ContestedSuitAuction.Estimate>of(BidPass.INSTANCE, pass, offer, bid);
    pass.sampleSettlements.addAll(List.of(0, 0, 0, 0, 0, 0));
    bid.sampleSettlements.addAll(List.of(-24, 8, 8, 8, 8, 80));
    bid.bidderIsAlly().settlement = 88;
    bid.risk.record(true, result(Trump.NO_TRUMP, 12));
    assertEquals(offer, ContestedSuitAuction.confirmedDefense(totals, hand));
    bid.sampleSettlements.set(0, -32);
    bid.bidderIsAlly().settlement = 80;
    assertEquals(BidPass.INSTANCE, ContestedSuitAuction.confirmedDefense(totals, hand));
  }

  @Test void dualControlDoesNotOverrideCollapsedBackRun() {
    var pass = new ContestedSuitAuction.Estimate();
    var bid = new ContestedSuitAuction.Estimate();
    var offer = new BidOffer(new Bid(16, Trump.NO_TRUMP));
    var hand = BiddingHand.from(CardParser.parseList("DK D3 D8 D7 D6 H9 CA DQ JK SA"));
    var totals = Map.<BiddingAction, ContestedSuitAuction.Estimate>of(BidPass.INSTANCE, pass, offer, bid);
    pass.sampleSettlements.addAll(List.of(-70, 0, 0, 0, 0, 0));
    bid.sampleSettlements.addAll(List.of(-60, 10, 10, 10, 10, 10));
    pass.bidderIsOpponent().settlement = -70;
    bid.bidderIsAlly().settlement = -10;
    bid.risk.record(false, result(Trump.NO_TRUMP, 5));
    assertEquals(offer, ContestedSuitAuction.confirmedDefense(totals, hand));
    bid.risk.record(true, result(Trump.NO_TRUMP, 5));
    assertEquals(BidPass.INSTANCE, ContestedSuitAuction.confirmedDefense(totals, hand));
  }

  @Test void oneJackpotCannotHideABackRunButClearGainCanWin() {
    var pass = new ContestedSuitAuction.Estimate();
    var bid = new ContestedSuitAuction.Estimate();
    var offer = new BidOffer(new Bid(15, Trump.NO_TRUMP));
    var totals = Map.<BiddingAction, ContestedSuitAuction.Estimate>of(BidPass.INSTANCE, pass, offer, bid);
    var loss = result(Trump.NO_TRUMP, 4);
    bid.risk.record(true, loss);
    pass.sampleSettlements.addAll(List.of(0, 0, 0));
    bid.sampleSettlements.addAll(List.of(-60, -4, 100));
    bid.bidderIsAlly().settlement = 36;
    assertEquals(BidPass.INSTANCE, ContestedSuitAuction.bestChoice(totals));
    pass.sampleSettlements.set(0, -75);
    pass.sampleSettlements.set(1, -19);
    pass.sampleSettlements.set(2, 85);
    pass.bidderIsAlly().settlement = -9;
    assertEquals(offer, ContestedSuitAuction.bestChoice(totals));
  }
}
