package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.model.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ContestedSideAlternativesTest {
  @ParameterizedTest
  @CsvSource({
      "CA CK CQ C9 C5 HA H5 D7 D4 S9 S4 S3 JK, DIAMOND",
      "HA HK HQ H9 H5 DA D5 C7 C4 S9 S4 S3 JK, CLUB"
  })
  void credibleRivalBidRetainsDistinctProtectedBurialsWithoutReplacingNormalPlans(
      String cards, Trump opponentTrump) {
    var weak = view(cards, opponentTrump, 15);
    var strong = view(cards, opponentTrump, 16);
    var explorer = new DiscardPlanExplorer();
    var original = new DiscardPlanExplorer(true, false);
    var base = original.explore(strong, strong.contract());
    var actual = explorer.explore(strong, strong.contract());
    assertTrue(actual.containsAll(base), "the signal is no reason to remove normal plans");
    var additional = actual.stream().filter(candidate -> !base.contains(candidate)).toList();
    assertFalse(additional.isEmpty(), "matching public suit evidence should add a burial comparison");
    assertTrue(additional.size() <= 2);
    var suit = PublicContractHistory.suitOf(opponentTrump).orElseThrow();
    for (var option : additional) {
      assertEquals(strong.contract(), option.plan().contract());
      assertTrue(option.plan().friend() instanceof CardFriend);
      var line = option.lines().get(suit.ordinal());
      assertTrue(line.size() == 0 || line.size() == 1 && line.hasWater());
      assertTrue(option.recoveryTops() > 0);
      for (var denomination : Suit.values()) {
        var before = DiscardLine.analyze(denomination, Trump.NO_TRUMP, strong.hand(), List.of());
        assertFalse(before.held().subList(0, before.tops()).stream()
            .anyMatch(option.plan().discarded()::contains));
      }
    }
    assertEquals(original.explore(weak, weak.contract()), explorer.explore(weak, weak.contract()));
    assertEquals(original.sampledCandidates(strong, strong.contract()),
        explorer.sampledCandidates(strong, strong.contract()));
  }

  private static DiscardView view(String cards, Trump opponentTrump, int height) {
    var seat = new Seat(0);
    var current = new Bid(16, Trump.NO_TRUMP);
    return new DiscardView(seat, current, CardParser.parseList(cards), List.of(
        new PublicBid(seat, new BidOffer(new Bid(14, Trump.NO_TRUMP))),
        new PublicBid(new Seat(1), new BidOffer(new Bid(height, opponentTrump))),
        new PublicBid(new Seat(2), BidPass.INSTANCE), new PublicBid(new Seat(3), BidPass.INSTANCE),
        new PublicBid(new Seat(4), BidPass.INSTANCE), new PublicBid(seat, new BidOffer(current)),
        new PublicBid(new Seat(1), BidPass.INSTANCE)));
  }
}
