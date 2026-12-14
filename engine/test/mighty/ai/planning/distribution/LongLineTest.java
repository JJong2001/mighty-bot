package mighty.ai.planning.distribution;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.ai.bidding.BiddingHand;
import mighty.ai.planning.*;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.friend.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class LongLineTest {
  private static final List<Card> BURIED = CardParser.parseList("C2 C4 H2");

  @Test
  void keepsSideAceAndCallsJokerAfterSideKing() {
    var own = CardParser.parseList("DK DT D9 D8 D7 D2 SA HA HK CA");
    var plan = NoTrumpOpeningPlanner.forCandidate(BiddingHand.from(own), BURIED, Joker.INSTANCE, 0, List.of());
    assertEquals(CardParser.parse("HK"), plan.opening().orElseThrow());
    assertEquals(new CardFriend(Joker.INSTANCE), plan.selection());
  }

  @Test
  void acePartnerWithSingletonCanReturnSideButSoloCannotLeadMightyAsDiamond() {
    var own = CardParser.parseList("DK DT D9 D8 D7 D2 SA JK HA CA");
    var hand = BiddingHand.from(own);
    var friend = CardParser.parse("DA");
    var plan = NoTrumpOpeningPlanner.forCandidate(hand, BURIED, friend, 0, List.of());
    var control = NoTrumpControlPlan.analyze(own, BURIED, Suit.DIAMOND);
    var random = new Random(131);
    int fallback = 0, direct = 0;
    for (int n = 0; n < 128; n++) {
      var deal = ConditionalDeal.sampleKnownBuried(own, BURIED, plan.selection(), random);
      var line = ControlRoute.longLine(deal, plan, control).orElseThrow();
      var partner = deal.hands().get(new Seat(deal.friendIndex()));
      boolean canReturn = partner.stream().anyMatch(c -> c instanceof StandardCard s
          && s.suit() == Suit.DIAMOND && !c.equals(friend));
      assertEquals(canReturn, line.returned());
      if (canReturn) direct++;
      else if (partner.stream().anyMatch(c -> c instanceof StandardCard s
          && (s.suit() == Suit.HEART || s.suit() == Suit.CLUB))) {
        assertTrue(line.sideEntry());
        fallback++;
      }
    }
    assertTrue(fallback > 0 && direct > 0);
    var solo = NoTrumpDistributionEvaluator.evaluateSolo(hand, BURIED);
    var top = NoTrumpDistributionEvaluator.evaluate(hand, BURIED, friend);
    assertTrue(solo.twentyRate() < top.twentyRate());
  }

  @Test
  void unavailableReturnDoesNotDrawADiamondWithMighty() {
    var own = CardParser.parseList("DK DT D9 D8 D7 D2 SA HA HK CA");
    var hand = BiddingHand.from(own);
    var plan = NoTrumpOpeningPlanner.forCandidate(hand, BURIED, Joker.INSTANCE, 0, List.of());
    var control = NoTrumpControlPlan.analyze(own, BURIED, Suit.DIAMOND);
    var random = new Random(812);
    int blocked = 0;
    for (int i = 0; i < 128; i++) {
      var deal = ConditionalDeal.sampleKnownBuried(own, BURIED, plan.selection(), random)
          .afterOpening(plan.opening().orElseThrow());
      var result = ControlRoute.longLine(deal, plan, control).orElseThrow();
      assertEquals(deal.hands().get(new Seat(deal.friendIndex())).stream()
          .anyMatch(c -> c instanceof StandardCard s && s.suit() == Suit.DIAMOND), result.returned());
      if (!result.returned() && result.mainLosses() > 0) blocked++;
    }
    assertTrue(blocked > 0);
  }
}
