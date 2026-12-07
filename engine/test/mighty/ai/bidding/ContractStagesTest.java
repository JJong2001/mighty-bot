package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.preparation.PreparationPlanner;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class ContractStagesTest {
  private static final Seat SELF = new Seat(0);
  private static final Bid FIFTEEN_NO_TRUMP = new Bid(15, Trump.NO_TRUMP);
  private static final Bid SIXTEEN_SPADE = new Bid(16, Trump.SPADE);

  @Test
  void sixteenSpadesCanStartAtFifteenNoTrumpAndRestoreBeforeKitty() {
    var cards = CardParser.parseList("S2 S5 SJ SK H4 H7 C5 C9 D4 DA");
    var standing = new Bid(15, Trump.HEART);
    var offers = new FirstBidPolicy(BiddingHand.from(cards)).genuineOffers(
        List.of(new BidOffer(FIFTEEN_NO_TRUMP), new BidOffer(SIXTEEN_SPADE)));
    assertEquals(List.of(new BidOffer(FIFTEEN_NO_TRUMP), new BidOffer(SIXTEEN_SPADE)), offers);
    var auction = List.of(
        new PublicBid(new Seat(4), new BidOffer(standing)),
        new PublicBid(SELF, new BidOffer(FIFTEEN_NO_TRUMP)));
    assertEquals(SIXTEEN_SPADE, new PreparationPlanner().beforeKittyContract(
        cards, FIFTEEN_NO_TRUMP, FIFTEEN_NO_TRUMP, SELF, auction));
  }

  @Test
  void postKittyRechecksSpadesAndSkipsDiscardSearchForUnqualifiedSuits() {
    var cards = CardParser.parseList("S2 S3 S8 S9 SK D2 D5 D8 DJ C9");
    var kitty = CardParser.parseList("H4 D7 DA");
    var award = new Bid(15, Trump.DIAMOND);
    var unseen = new ArrayList<>(DeckFactory.create());
    unseen.removeAll(cards);
    unseen.removeAll(kitty);
    var round = PreparedRoundEvaluator.createRound(cards, award, kitty, unseen);
    var service = RoundService.strategic();
    var rows = new ArrayList<String>();
    var trace = Logger.getLogger("mighty.ai.contract");
    var old = trace.getLevel();
    var handler = new Handler() {
      @Override public void publish(LogRecord record) { rows.add(record.getMessage()); }
      @Override public void flush() {}
      @Override public void close() {}
    };
    trace.addHandler(handler);
    trace.setLevel(Level.FINE);
    try {
      // 바닥 전 유효 선택을 고정하고 뒤에 받은 13장으로 실전 준비를 진행합니다.
      round.takeKitty(SELF);
      service.advance(round);
      service.advance(round);
    } finally {
      trace.removeHandler(handler);
      trace.setLevel(old);
    }
    assertTrue(rows.stream().anyMatch(s -> s.contains("denominations=[SPADE, DIAMOND]")), rows.toString());
    assertTrue(rows.stream().anyMatch(s -> s.startsWith("DISCARD rankings=")
        && s.contains("trump=SPADE")), rows.toString());
    assertFalse(rows.stream().anyMatch(s -> s.startsWith("DISCARD rankings=")
        && (s.contains("HEART") || s.contains("CLUB") || s.contains("NO_TRUMP"))), rows.toString());
    assertEquals(new Bid(17, Trump.SPADE), round.contract());
  }

  @Test
  void sampledPreparationNeverRanksAllDiscardCombinations() {
    var cards = CardParser.parseList("S2 S3 S8 S9 SK D2 D5 D8 DJ C9");
    var kitty = CardParser.parseList("H4 D7 DA");
    var award = new Bid(15, Trump.DIAMOND);
    var unseen = new ArrayList<>(DeckFactory.create());
    unseen.removeAll(cards);
    unseen.removeAll(kitty);
    var round = PreparedRoundEvaluator.createRound(cards, award, kitty, unseen);
    var plan = BidExpectedScoreEvaluator.sampledPreparation(round, award, award);
    assertEquals(award, plan.contract());
    assertEquals(3, plan.discarded().size());
    assertTrue(round.discardView(SELF).hand().containsAll(plan.discarded()));
  }
}
