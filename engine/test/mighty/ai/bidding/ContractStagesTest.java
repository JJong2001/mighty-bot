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
import mighty.game.round.ChipEvaluation;
import mighty.game.friend.CardFriend;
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
  void postKittyConsidersSpadesButKeepsDiamondsOnActualSettlement() {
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
    var balances = new java.util.LinkedHashMap<Seat, Integer>();
    for (int seat = 0; seat < 5; seat++) balances.put(new Seat(seat), 40);
    var table = new ChipEvaluation.Table(List.copyOf(balances.keySet()), balances, 0);
    try (var scoring = ChipEvaluation.bind(table, SELF)) {
      service.advance(round);
      assertEquals(award, round.contract());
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
    assertTrue(rows.stream().anyMatch(s -> s.startsWith("FINAL_SETTLEMENT candidate=Bid[points=17, trump=SPADE]")),
        rows.toString());
    assertEquals(award, round.contract());
    assertEquals(new CardFriend(CardParser.parse("SA")), round.friendSelection().orElseThrow());
  }

  @Test
  @org.junit.jupiter.api.DisplayName("표본 준비에서 닷다리를 유지하고 관측한 13장 중 서로 다른 세 장을 묻는다")
  void sampledPreparationKeepsTheAwardAndDiscardsThreeDistinctCards() {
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
    assertEquals(3, plan.discarded().stream().distinct().count());
    assertTrue(round.discardView(SELF).hand().containsAll(plan.discarded()));
  }
}
