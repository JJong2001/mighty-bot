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
    if (n > 1) Collections.rotate(plays, -1);
    return new PublicTrick(new TrickNumber(n), plays, seats.get(winner));
  }

  @Test void distinguishesSideLossFromRepeatedTrumpLoss() {
    var tricks = List.of(trick(1, 1, "H2 HA H4 H5 H6"),
        trick(2, 1, "D5 DA D6 D2 D4"), trick(3, 2, "DQ DJ DK D3 D7"));
    assertTrue(MainSuitRisk.collapsed(result(Trump.DIAMOND, 5), tricks));
    assertFalse(MainSuitRisk.collapsed(result(Trump.CLUB, 5), tricks));
    assertFalse(MainSuitRisk.collapsed(result(Trump.DIAMOND, 15), tricks));
    assertFalse(MainSuitRisk.collapsed(result(Trump.DIAMOND, 5), tricks.subList(1, 3)));
  }

  @Test void noTrumpCountsOnlyTheLongSuitAndResetsOnFriendWin() {
    assertTrue(MainSuitRisk.collapsed(result(Trump.NO_TRUMP, 7), noTrumpHistory(false)));
    assertFalse(MainSuitRisk.collapsed(result(Trump.NO_TRUMP, 8), noTrumpHistory(true)));
  }

  // 자리 순서로 기록한 50장이다. 나머지 HQ CQ JK는 묻은 카드다.
  // 2구 DK와 D9의 위치만 바꿔 프렌드가 연패를 끊는 경계를 검증한다.
  private List<PublicTrick> noTrumpHistory(boolean friendWins) {
    var tricks = new ArrayList<PublicTrick>();
    var used = new HashSet<Card>();
    int leader = 0;
    for (var row : List.of("D2 DA D3 D4 D5", friendWins ? "D6 D9 D7 D8 DK" : "D6 DK D7 D8 D9",
        "D10 DQ H2 H3 DJ", "HA H4 H5 H6 H7", "H8 HK H9 H10 HJ", "C2 CA C3 C4 C5",
        "CK C6 C7 C8 C9", "S2 SA S3 S4 S5", "S6 SK S7 S8 S9", "SQ S10 SJ C10 CJ")) {
      var cards = CardParser.parseList(row);
      var plays = new ArrayList<PublicPlay>();
      for (int offset = 0; offset < 5; offset++) {
        int i = (leader + offset) % 5;
        assertTrue(used.add(cards.get(i)));
        plays.add(new PublicPlay(seats.get(i), new StandardPlay((StandardCard) cards.get(i), false)));
      }
      var n = new TrickNumber(tricks.size() + 1);
      var winner = mighty.game.rule.Rules.currentWinner(Trump.NO_TRUMP, n, plays).orElseThrow().seat();
      tricks.add(new PublicTrick(n, plays, winner));
      leader = winner.index();
    }
    assertEquals(seats.get(friendWins ? 4 : 1), tricks.get(1).winner());
    return tricks;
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
