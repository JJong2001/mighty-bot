package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.ai.play.opposition.OppositionStrategy;
import mighty.game.bidding.Bid;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.View;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

/** Actual legal deals: public certain set takes precedence over retaining connected AK. */
class OppositionGuaranteedSetPointTest {
  private static final Trump TRUMP = Trump.DIAMOND;

  private static View deal(int points, boolean mustFollow, boolean last) {
    // A fully specified deck; the policy receives only the current defender's View.
    var hands = List.of(
        "SA HA H6 H7 H8 H9 HT HJ HQ HK",
        mustFollow ? "S2 JK H2 H3 D8 H5 C2 C3 C4 C5" : "S2 JK H2 H3 H4 H5 C2 C3 C4 C5",
        mustFollow ? "S3 DA DK D2 D3 D4 D5 D6 D7 H4" : "S3 DA DK D2 D3 D4 D5 D6 D7 D8",
        "S4 S6 S7 S8 S9 ST SJ SQ SK D9",
        "S5 DT DJ DQ C6 C7 C8 C9 CT CJ");
    var first = row(1, TRUMP, p(0, "SA"), p(1, "S2"), p(2, "S3"), p(3, "S4"), p(4, "S5"));
    var bid = new Bid(points, TRUMP);
    if (last) {
      // Move the AK defender from seat 2 to seat 4. Earlier allies discard without scoring.
      hands = List.of(hands.get(0), hands.get(1), "S3 DT DJ DQ C6 C7 C8 C9 CT CJ",
          hands.get(3), mustFollow ? "S5 DA DK D2 D3 D4 D5 D6 D7 H4" : "S5 DA DK D2 D3 D4 D5 D6 D7 D8");
      return replay(bid, bid, SpecialFriend.NONE, hands, "CQ CK CA", List.of(first),
          List.of(p(0, "HA"), p(1, "JK"), p(2, "C6"), p(3, "S6")));
    }
    return replay(bid, bid, SpecialFriend.NONE, hands, "CQ CK CA", List.of(first),
        List.of(p(0, "HA"), p(1, "JK")));
  }

  @Test void feedsSettingKingBeforeAnotherDefenderMightSupplyIt() {
    checkSettingPoint(deal(19, false, false));
  }
  @Test void feedsSettingKingAsLastDefender() {
    checkSettingPoint(deal(19, false, true));
  }
  @Test void feedsOnAlliedJokerLeadingTrumpInsteadOfHoardingBothHonors() {
    var hands = List.of("SA H2 H6 H7 H8 H9 HT HJ HQ HK",
        "S2 JK HA H3 H4 H5 C2 C3 C4 C5", "S3 DA DK D2 D3 D4 D5 D6 D7 C7",
        "S4 S6 S7 S8 S9 ST SJ SQ SK D9", "S5 DT DJ DQ C6 D8 C8 C9 CT CJ");
    var first = row(1, TRUMP, p(0, "SA"), p(1, "S2"), p(2, "S3"), p(3, "S4"), p(4, "S5"));
    var second = row(2, TRUMP, p(0, "H6"), p(1, "HA"), p(2, "C7"), p(3, "S6"), p(4, "C6"));
    var bid = new Bid(19, TRUMP);
    var view = replay(bid, bid, SpecialFriend.NONE, hands, "CQ CK CA", List.of(first, second),
        List.of(new mighty.game.trick.PublicPlay(new mighty.game.Seat(1),
            new mighty.game.action.JokerLead(mighty.model.Suit.DIAMOND))));
    checkSettingPoint(view);
  }
  @Test void rejectsTheOldContractTrialDeferralWhenTheActualPointSets() {
    var trump = Trump.SPADE;
    var bid = new Bid(16, trump);
    var view = replay(bid, bid, SpecialFriend.NONE,
        List.of("HT D8 S5 S9 DA S7 SQ D4 H2 H6", "DT SK D3 D7 CJ JK H7 C3 HK CA",
            "CK S2 HJ S6 H3 H4 DJ HQ D2 SA", "C4 CQ S8 S3 SJ H9 D6 S4 DQ DK",
            "H5 C6 H8 C2 C5 ST HA D5 C9 C8"), "D9 CT C7",
        List.of(row(1, trump, p(0, "H2"), p(1, "HK"), p(2, "HJ"), p(3, "H9"), p(4, "H5")),
            row(2, trump, p(1, "DT"), p(2, "DJ"), p(3, "DK"), p(4, "D5"), p(0, "DA")),
            row(3, trump, p(0, "S9"), p(1, "SK"), p(2, "S2"), p(3, "S3"), p(4, "ST")),
            row(4, trump, p(1, "CJ"), p(2, "CK"), p(3, "CQ"), p(4, "C5"), p(0, "S5"))),
        List.of(p(0, "D4"), p(1, "D7"), p(2, "D2")));
    var policy = new RulePlayPolicy();
    assertEquals(card("DQ"), policy.choose(view).card());
    assertEquals(card("DQ"), policy.chooseForContractTrial(view).card());
  }
  private static void checkSettingPoint(View view) {
    var policy = new RulePlayPolicy();
    var live = policy.recommend(view);
    var trial = policy.chooseForContractTrial(view);
    assertEquals(card("DK"), live.action().card(), live.reason());
    assertEquals(live.action(), trial);
    assertTrue(new PlayFacts(view).legalActions().contains(live.action()));
  }
  @Test void preservesOtherStrategiesWhenOnePointDoesNotYetSet() {
    var v = deal(18, false, false);
    assertTrue(OppositionStrategy.guaranteedSetPoint(v, new PlayFacts(v)).isEmpty());
  }
  @Test void doesNotOverrideAlreadySet() {
    var v = deal(20, false, false);
    assertTrue(OppositionStrategy.guaranteedSetPoint(v, new PlayFacts(v)).isEmpty());
  }
  @Test void doesNotOverrideMandatorySuitFollow() {
    var v = deal(19, true, false);
    assertTrue(OppositionStrategy.guaranteedSetPoint(v, new PlayFacts(v)).isEmpty());
    assertEquals(card("H4"), new RulePlayPolicy().choose(v).card());
  }
}
