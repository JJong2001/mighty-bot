package mighty.ai.evaluation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import mighty.ai.preparation.PreparationPlan;
import mighty.data.CardParser;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.model.StandardCard;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class ReturnStratifiedDealsTest {
  private static final Bid NT = new Bid(18, Trump.NO_TRUMP);
  private static final StandardCard ANCHOR = (StandardCard) CardParser.parse("CA");
  private static final List<mighty.model.Card> SEEN =
      CardParser.parseList("C2 C7 CK SA JK S3 S8 HA H2 H7 D4 D8 DQ");

  private static PreparationPlan plan(String opener, String friend) {
    return new PreparationPlan(NT, CardParser.parseList("D4 D8 DQ"),
        new CardFriend(CardParser.parse(friend)), "",
        Optional.of((StandardCard) CardParser.parse(opener)));
  }

  @Test
  void sampledPoolsContainExactlyTheUnknownDeckAndBalanceEveryPrefixBlock() {
    var input = plan("C2", "CA");
    var one = ReturnStratifiedDeals.create(SEEN, input, 466L).orElseThrow();
    var two = ReturnStratifiedDeals.create(SEEN, input, 466L).orElseThrow();
    var unknown = new HashSet<>(DeckFactory.create());
    unknown.removeAll(SEEN);
    var seats = new HashSet<Integer>();
    for (int i = 0; i < 32; i++) {
      var draw = one.next();
      assertEquals(two.next(), draw);
      assertEquals(40, draw.size());
      assertEquals(unknown, new HashSet<>(draw));
      assertTrue(seats.add(draw.indexOf(ANCHOR) / 10));
      if (i % 4 == 3) seats.clear();
    }
    assertThrows(NoSuchElementException.class, one::next);
  }

  @Test
  void onlyAnExternalOrdinaryFriendWithASameSuitLeadQualifies() {
    assertTrue(ReturnStratifiedDeals.create(SEEN, plan("HA", "CA"), 1).isEmpty());
    assertTrue(ReturnStratifiedDeals.create(SEEN, plan("S3", "SA"), 1).isEmpty());
    assertTrue(ReturnStratifiedDeals.create(SEEN, plan("C2", "CK"), 1).isEmpty());
    assertTrue(ReturnStratifiedDeals.create(SEEN, plan("C2", "JK"), 1).isEmpty());
    var second = new PreparationPlan(NT, CardParser.parseList("D4 D8 DQ"),
        new CardFriend(ANCHOR), "", Optional.of((StandardCard) CardParser.parse("HA")),
        Optional.of((StandardCard) CardParser.parse("C2")));
    assertTrue(ReturnStratifiedDeals.create(SEEN, second, 1).isPresent());
  }

  @Test
  void quantileInverseFollowsTheExactOneSuccessHypergeometricBoundary() {
    // The returner draws 9 among 39: a particular extra card is held with probability 9/39.
    double zero = 30.0 / 39;
    assertEquals(0, ReturnStratifiedDeals.additionalSuitCount(1, 38, zero - 1e-8));
    assertEquals(1, ReturnStratifiedDeals.additionalSuitCount(1, 38, zero + 1e-8));
    assertEquals(0, ReturnStratifiedDeals.additionalSuitCount(0, 39, .999));
    assertEquals(9, ReturnStratifiedDeals.additionalSuitCount(39, 0, .001));
  }
}
