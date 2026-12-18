package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.observation.DiscardView;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class SuitedContestedRecoveryTest {
  private static final Seat SELF = new Seat(0);
  private static final Bid CURRENT = new Bid(16, Trump.NO_TRUMP);
  private static final Bid EIGHTEEN = new Bid(18, Trump.SPADE);
  private static final List<PublicBid> AUCTION = List.of(
      new PublicBid(SELF, new BidOffer(new Bid(15, Trump.NO_TRUMP))),
      new PublicBid(new Seat(1), new BidOffer(new Bid(16, Trump.SPADE))),
      new PublicBid(SELF, new BidOffer(CURRENT)));

  @Test void exactBrokenContinuationHasUncoveredPressureButNotADeterminedCardOwner() {
    var kept = CardParser.parseList("CA DQ DJ SA DK C9 S8 JK SJ D8");
    var buried = CardParser.parseList("C4 C7 CQ");
    var line = DiscardLine.analyze(Suit.SPADE, Trump.SPADE, kept, buried);
    assertEquals(3, line.size());
    assertEquals(1, line.tops());
    assertEquals(2, SuitedFullAdmission.contestedRecoveryFloor(
        CURRENT, EIGHTEEN, SELF, AUCTION, line, 1, true));
    assertEquals(0, SuitedFullAdmission.contestedRecoveryFloor(
        CURRENT, EIGHTEEN, SELF, List.of(), line, 1, true));
    assertEquals(0, SuitedFullAdmission.contestedRecoveryFloor(
        CURRENT, EIGHTEEN, SELF, AUCTION, line, 2, true));
    assertEquals(0, SuitedFullAdmission.contestedRecoveryFloor(
        CURRENT, EIGHTEEN, SELF, AUCTION, line, 1, false));
    assertEquals(0, SuitedFullAdmission.contestedRecoveryFloor(
        CURRENT, CURRENT, SELF, AUCTION, line, 1, true));
    assertEquals(0, SuitedFullAdmission.contestedRecoveryFloor(
        CURRENT, new Bid(18, Trump.NO_TRUMP), SELF, AUCTION, line, 1, true));
  }

  @Test void noBlanketShortTrumpBanWhenTopRunIsEstablished() {
    var kept = CardParser.parseList("CA DQ DJ SA SK C9 SQ JK SJ D8");
    var line = DiscardLine.analyze(Suit.SPADE, Trump.SPADE, kept, List.of());
    assertTrue(line.tops() >= 2);
    assertEquals(0, SuitedFullAdmission.contestedRecoveryFloor(
        CURRENT, EIGHTEEN, SELF, AUCTION, line, 1, true));
  }

  @Test void explorerDropsTheExactVoluntaryEighteenRecoveryWithoutRemovingCurrentBid() {
    var seen = CardParser.parseList("CA DQ DJ CQ SA DK C9 S8 JK SJ C4 C7 D8");
    var view = new DiscardView(SELF, CURRENT, seen, AUCTION);
    var candidates = new DiscardPlanExplorer().explore(view, CURRENT);
    assertTrue(candidates.stream().anyMatch(c -> c.plan().contract().equals(CURRENT)));
    assertFalse(candidates.stream().anyMatch(c -> c.plan().contract().equals(EIGHTEEN)));
    assertFalse(new DiscardPlanExplorer().sampledCandidates(view, CURRENT).stream()
        .anyMatch(c -> c.plan().contract().equals(EIGHTEEN)));
  }
}
