package mighty.ai.bidding;

import static mighty.model.Trump.*;
import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.List;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.DealFormat;
import mighty.game.deal.DealParticipants;
import mighty.game.observation.BiddingView;
import org.junit.jupiter.api.Test;

class NoTrumpRebidRevisedTest {
  private static final Seat SELF = new Seat(0);
  private static final Seat RIVAL = new Seat(1);

  private static BidOffer bid(int n, mighty.model.Trump trump) {
    return new BidOffer(new Bid(n, trump));
  }

  private static BiddingState auction(mighty.model.Trump attack) {
    var seats = List.of(SELF, RIVAL, new Seat(2), new Seat(3), new Seat(4));
    var state = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, seats), SELF)
        .submit(new PublicBid(SELF, bid(15, NO_TRUMP)))
        .submit(new PublicBid(RIVAL, bid(16, attack)));
    for (int i = 2; i < seats.size(); i++) {
      state = state.submit(new PublicBid(seats.get(i), BidPass.INSTANCE));
    }
    return state;
  }

  @Test void keepsIndependentSideAceSeparateFromMainAceAndMighty() {
    var withSide = BiddingHand.from(CardParser.parseList("SA S4 DA DQ D8 H9 CA C8 C2 JK"));
    var withoutSide = BiddingHand.from(CardParser.parseList("SA S4 DA DQ D8 H9 CJ C8 C2 JK"));
    var good = NoTrumpRebidRevised.assess(withSide, DIAMOND);
    var weak = NoTrumpRebidRevised.assess(withoutSide, DIAMOND);
    assertTrue(good.main().sideAce());
    assertTrue(good.eligible());
    assertFalse(weak.main().sideAce());
    assertFalse(weak.eligible());
    assertTrue(weak.mighty());
  }

  @Test void isolatedAceRemainsASideEntryEvenWithoutAFormedMain() {
    var hand = BiddingHand.from(CardParser.parseList("SA SJ DA HK H5 H4 CQ C8 C4 JK"));
    var qualification = NoTrumpRebidRevised.assess(hand, DIAMOND);
    assertNotEquals(mighty.model.Suit.DIAMOND, qualification.main().suit());
    assertTrue(qualification.main().sideAce());
    assertTrue(qualification.eligible());
    assertFalse(qualification.conversion());
  }

  @Test void qualifiesLongTrumpWithoutConfusingEntryAndPreemption() {
    var noTrump = BiddingHand.from(CardParser.parseList("SA S9 DA DT D9 D7 D6 D4 D3 C8"));
    var withTrump = BiddingHand.from(CardParser.parseList("SA S9 DA DT D9 D7 D6 D4 D3 H8"));
    var strong = NoTrumpRebidRevised.assess(noTrump, HEART);
    var covered = NoTrumpRebidRevised.assess(withTrump, HEART);
    var candidates = List.of(bid(16, NO_TRUMP), bid(17, DIAMOND));
    assertTrue(strong.preemption());
    assertFalse(covered.preemption());
    assertEquals(candidates, NoTrumpRebidRevised.offers(strong, new Bid(16, HEART), candidates, List.of()));
    assertEquals(List.of(bid(16, NO_TRUMP)),
        NoTrumpRebidRevised.offers(covered, new Bid(16, HEART), candidates, List.of()));
  }

  @Test void recognizesOnlyTheCorrectOrderAndOriginalOffer() {
    var open = new PublicBid(SELF, bid(15, NO_TRUMP));
    var attack = new PublicBid(RIVAL, bid(16, HEART));
    assertEquals(java.util.Optional.of(HEART), NoTrumpRebidRevised.initialAttack(SELF, List.of(open, attack)));
    assertTrue(NoTrumpRebidRevised.initialAttack(SELF, List.of(attack, open)).isEmpty());
    assertTrue(NoTrumpRebidRevised.initialAttack(RIVAL, List.of(open, attack)).isEmpty());
    assertTrue(NoTrumpRebidRevised.initialAttack(SELF,
        List.of(new PublicBid(SELF, bid(14, HEART)), open, attack)).isEmpty());
  }

  @Test void highBidSupportLeavesBidderOwnershipUnprovenAndRejectsABuriedKing() {
    var hands = BiddingHand.from(CardParser.parseList("SA SK S9 HA HQ H4 CA C9 C4 JK"));
    var history = List.of(new PublicBid(SELF, bid(15, NO_TRUMP)),
        new PublicBid(RIVAL, bid(16, HEART)), new PublicBid(SELF, bid(16, NO_TRUMP)),
        new PublicBid(RIVAL, bid(18, HEART)));
    var property = NoTrumpRebidRevised.PROPERTY;
    var old = System.getProperty(property);
    var eighteen = new Bid(18, NO_TRUMP);
    try {
      System.setProperty(property, "true");
      var plan = NoTrumpRebidRevised.rivalKingSupport(hands, SELF, history, eighteen, List.of());
      assertEquals(CardParser.parseList("HK").get(0), plan.orElseThrow().called());
      assertTrue(NoTrumpRebidRevised.rivalKingSupport(hands, SELF, history, eighteen,
          CardParser.parseList("HK")).isEmpty());
      assertTrue(NoTrumpRebidRevised.rivalKingSupport(hands, SELF, history, new Bid(20, NO_TRUMP),
          List.of()).isEmpty());
      System.clearProperty(property);
      assertTrue(NoTrumpRebidRevised.rivalKingSupport(hands, SELF, history, eighteen, List.of()).isEmpty());
    } finally {
      if (old == null) System.clearProperty(property);
      else System.setProperty(property, old);
    }
  }

  @Test void defaultIsOffAndOptInReachesMatchedComparisonAtNormalEntry() {
    var property = NoTrumpRebidRevised.PROPERTY;
    var old = System.getProperty(property);
    var priority = NoTrumpRebidRevised.PRIORITY;
    var oldPriority = System.getProperty(priority);
    try {
      System.clearProperty(property);
      assertFalse(NoTrumpRebidRevised.enabled());
      System.setProperty(priority, "false");
      System.setProperty(property, "true");
      var view = new BiddingView(SELF, CardParser.parseList("SA S4 DA DQ D8 H9 CA C8 C2 JK"), 40,
          auction(DIAMOND));
      var trace = new AuctionDiagnostics();
      var action = new RuleBiddingPolicy(Duration.ofSeconds(10)).choose(view, trace);
      assertTrue(LegalBiddingActions.bidAndPassActions(view.bidding()).contains(action));
      assertTrue(trace.counts.get(AuctionDiagnostics.Counter.BASE_PAIRS.ordinal()) > 0, trace.additional);
      assertTrue(trace.additional.startsWith("B08-R"), trace.additional);
    } finally {
      if (oldPriority == null) System.clearProperty(priority);
      else System.setProperty(priority, oldPriority);
      if (old == null) System.clearProperty(property);
      else System.setProperty(property, old);
    }
  }
}
