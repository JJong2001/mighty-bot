package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import mighty.data.CardParser;
import mighty.game.bidding.Bid;
import mighty.game.observation.DiscardView;
import mighty.game.Seat;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class SuitedFullAdmissionTest {
  private static final Bid CURRENT = new Bid(16, Trump.NO_TRUMP);
  private static final Bid FULL_SPADE = new Bid(20, Trump.SPADE);

  @Test void dropsTheExactExposedFullCandidateWithoutTouchingOrdinaryOrMandatoryContracts() {
    var kept = CardParser.parseList("DJ CA CQ DQ SA DK S8 JK SJ D8");
    var buried = CardParser.parseList("C4 C7 C9");
    assertFalse(SuitedFullAdmission.allows(CURRENT, FULL_SPADE, kept, buried));
    assertTrue(SuitedFullAdmission.allows(CURRENT, new Bid(18, Trump.SPADE), kept, buried));
    assertTrue(SuitedFullAdmission.allows(CURRENT, new Bid(20, Trump.NO_TRUMP), kept, buried));
    assertTrue(SuitedFullAdmission.allows(FULL_SPADE, FULL_SPADE, kept, buried));
  }

  @Test void keepsShortTrumpDrawTrialWithBothOwnedControlsAndKeepsNaturalTopRuns() {
    var shortBoth = CardParser.parseList("HJ H10 H8 H5 SA JK DA D5 CA CK");
    var buried = CardParser.parseList("D9 C6 S3");
    assertTrue(SuitedFullAdmission.allows(CURRENT, new Bid(20, Trump.HEART), shortBoth, buried));
    var natural = CardParser.parseList("S2 CA CQ DQ SA SK S8 JK SJ D8");
    assertTrue(SuitedFullAdmission.allows(CURRENT, FULL_SPADE, natural, CardParser.parseList("C4 C7 C9")));
  }

  @Test void lengthDoesNotBuyMissingControlsAndThreeNaturalTopsAreStillEligible() {
    var longWeak = CardParser.parseList("H7 H6 H5 H4 H3 DA DK CQ CJ D2");
    var shortStrong = CardParser.parseList("HA HK HQ SA DA DK CA CK CQ CJ");
    var buried = CardParser.parseList("D9 C6 S3");
    var fullHeart = new Bid(20, Trump.HEART);
    assertFalse(SuitedFullAdmission.allows(CURRENT, fullHeart, longWeak, buried));
    assertTrue(SuitedFullAdmission.allows(CURRENT, fullHeart, shortStrong, buried));
  }

  @Test void explorerAppliesTheGateButStillOffersTheCurrentContract() {
    var seen = CardParser.parseList("DJ CA CQ DQ SA DK C9 S8 JK SJ C4 C7 D8");
    var view = new DiscardView(new Seat(0), CURRENT, seen);
    var candidates = new DiscardPlanExplorer().explore(view, CURRENT);
    assertTrue(candidates.stream().anyMatch(c -> c.plan().contract().equals(CURRENT)));
    assertFalse(candidates.stream().anyMatch(c -> c.plan().contract().equals(FULL_SPADE)));
  }
}
