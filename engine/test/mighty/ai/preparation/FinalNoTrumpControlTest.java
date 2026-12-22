package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.GamePhase;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.ContractChangeRules;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.game.rule.Rules;
import mighty.model.Joker;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class FinalNoTrumpControlTest {
  private static final Bid AWARD = new Bid(15, Trump.NO_TRUMP);
  private static final Seat SELF = new Seat(0);

  @Test
  void reportedSixteenClubDoesNotBecomeSeventeenNoTrumpAfterKitty() {
    var club = new Bid(16, Trump.CLUB);
    var hearts = new Bid(15, Trump.HEART);
    var self = new Seat(1);
    var cards = CardParser.parseList("S2 S7 SJ HA D9 DQ C4 C5 CA JK S10 HJ D2");
    var auction = java.util.List.of(
        new mighty.game.bidding.PublicBid(new Seat(0), new mighty.game.bidding.BidOffer(hearts)),
        new mighty.game.bidding.PublicBid(self, new mighty.game.bidding.BidOffer(club)),
        new mighty.game.bidding.PublicBid(new Seat(2), mighty.game.bidding.BidPass.INSTANCE),
        new mighty.game.bidding.PublicBid(new Seat(3), mighty.game.bidding.BidPass.INSTANCE),
        new mighty.game.bidding.PublicBid(new Seat(4), mighty.game.bidding.BidPass.INSTANCE),
        new mighty.game.bidding.PublicBid(new Seat(0), mighty.game.bidding.BidPass.INSTANCE));
    var plan = new PreparationPlanner().choose(new DiscardView(self, club, cards, auction));
    var overreach = new Bid(17, Trump.NO_TRUMP);
    assertTrue(ContractChangeRules.canChange(club, club, overreach, GamePhase.DISCARD));
    mighty.testing.PolicyOracleProbe.verify("BID-05 retain uncontrolled NT", plan.contract(), overreach,
        chosen -> assertNotEquals(Trump.NO_TRUMP, chosen.trump()));
  }

  @Test
  void noSpecialsRulesOutHoldingOrRaisingNoTrumpBeforeRollouts() {
    var cards = CardParser.parseList("SQ S7 HA HT H2 DQ D4 CA CK C9 C8 C6 C4");
    var records = new ArrayList<String>();
    var logger = Logger.getLogger("mighty.ai.contract");
    var old = logger.getLevel();
    var handler = new Handler() {
      public void publish(LogRecord record) { records.add(record.getMessage()); }
      public void flush() {}
      public void close() {}
    };
    logger.setLevel(Level.FINE);
    logger.addHandler(handler);
    long start = System.nanoTime();
    try {
      var plan = new PreparationPlanner().choose(new DiscardView(SELF, AWARD, cards));
      assertFalse(ContractChangeRules.canChange(AWARD, AWARD, new Bid(16, Trump.CLUB),
          GamePhase.DISCARD));
      assertEquals(new Bid(17, Trump.CLUB), plan.contract());
      assertTrue(records.stream().filter(s -> s.startsWith("FINAL_SETTLEMENT"))
          .noneMatch(s -> s.contains("NO_TRUMP") || s.contains("N.T.")), records.toString());
      System.out.printf("Uncontrolled NT: %s %s, %.3f ms, %s%n", plan.contract(),
          plan.discarded(), (System.nanoTime() - start) / 1e6, records);

      var pool = new ArrayList<>(DeckFactory.create());
      pool.removeAll(cards);
      var round = PreparedRoundEvaluator.createRound(cards.subList(0, 10), AWARD,
          cards.subList(10, 13), pool);
      round.takeKitty(SELF);
      var service = RoundService.strategic();
      service.advance(round);
      service.advance(round);
      assertEquals(plan.contract(), round.contract());
      assertEquals(plan.friend(), round.friendSelection().orElseThrow());
    } finally {
      logger.removeHandler(handler);
      logger.setLevel(old);
    }
  }

  @Test
  void callsJokerOnTheSecondLeadOnlyWithTheRetainedOpeningPlan() {
    var cards = CardParser.parseList("SA CA CK CQ C8 C3 HA H4 S8 D7 D2 H2 S2");
    var pool = new ArrayList<>(DeckFactory.create());
    pool.removeAll(cards);
    var round = PreparedRoundEvaluator.createRound(cards.subList(0, 10), AWARD,
        cards.subList(10, 13), pool);
    round.takeKitty(SELF);
    var buried = cards.subList(10, 13);
    round.discard(SELF, buried);
    // 마이티와 콜을 가진 주공이 클로버 운영을 위해 클로버 A 이외의 프렌드를 부릅니다.
    var start = new PreparationPlan(AWARD, buried,
        new CardFriend(CardParser.parse("DA")), "초구를 확보한 후 조커콜",
        java.util.Optional.of((mighty.model.StandardCard) CardParser.parse("CA")),
        java.util.Optional.of(Rules.gun(Trump.NO_TRUMP)));
    round.chooseFriend(SELF, start.friend());
    round.planOpeningLeads(SELF, start.openingLead().orElseThrow(), start.secondLead());
    var service = RoundService.strategic();
    service.advance(round);
    assertEquals(CardParser.parse("CA"), round.currentTrick().get(0).action().card());
    for (int i = 1; i < 6; i++) service.advance(round);
    var call = (mighty.game.action.StandardPlay) round.currentTrick().get(0).action();
    assertEquals(Rules.gun(Trump.NO_TRUMP), call.card());
    assertTrue(call.call());
  }

  @Test
  void explicitlyRecordsTheUnavoidableNoTrumpWhenChangeIsIllegal() {
    var bid = new Bid(19, Trump.NO_TRUMP);
    var cards = CardParser.parseList("SQ S7 HA HT H2 DQ D4 CA CK C9 C8 C6 C4");
    var records = new ArrayList<String>();
    var logger = Logger.getLogger("mighty.ai.contract");
    var handler = new Handler() {
      public void publish(LogRecord record) { records.add(record.getMessage()); }
      public void flush() {}
      public void close() {}
    };
    logger.addHandler(handler);
    try {
      var plan = new PreparationPlanner().choose(new DiscardView(SELF, bid, cards));
      assertEquals(bid, plan.contract());
      assertTrue(records.stream().anyMatch(s -> s.startsWith("FINAL_NO_TRUMP_FORCED")));
    } finally {
      logger.removeHandler(handler);
    }
  }
  @Test
  void survivingNoTrumpControlsBothResourcesAfterDiscards() {
    int checked = 0;
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    for (String cards : new String[] {
        "SA SK SQ S9 H2 CA CK C8 D2 DA D4 H7 JK",
        "SA SK SQ S9 H2 CA CK C8 D2 DA D4 H7 C3",
        "S7 SK SQ S9 H2 CA CK C8 D2 DA D4 H7 JK"}) {
      var hand = CardParser.parseList(cards);
      var plan = new PreparationPlanner().choose(new DiscardView(SELF, AWARD, hand));
      if (plan.contract().trump() != Trump.NO_TRUMP) continue;
      checked++;
      var kept = new ArrayList<>(hand);
      kept.removeAll(plan.discarded());
      assertTrue(kept.contains(mighty) || plan.friend().equals(new CardFriend(mighty)));
      assertTrue(kept.contains(Joker.INSTANCE) || plan.friend().equals(new CardFriend(Joker.INSTANCE))
          || (plan.openingLead().filter(kept::contains).isPresent()
              && plan.secondLead().filter(Rules.gun(Trump.NO_TRUMP)::equals)
                  .filter(kept::contains).isPresent()));
    }
    assertTrue(checked > 0, "At least one plan must exercise no-trump controls");
  }
}
