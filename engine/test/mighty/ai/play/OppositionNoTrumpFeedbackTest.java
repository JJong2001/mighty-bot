package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.bidding.Bid;
import mighty.game.friend.SpecialFriend;
import mighty.game.friend.NoFriend;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class OppositionNoTrumpFeedbackTest {

  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test
  void releasesTheSuitThatCannotSurviveBothSpecials() {
    var nt = Trump.NO_TRUMP;
    var a = row(1, nt, p(0, "SK"), p(1, "S2"), p(2, "S3"), p(3, "S4"), p(4, "S5"));
    var b = row(2, nt, p(0, "SQ"), p(1, "S6"), p(2, "D2"), p(3, "H2"), p(4, "S7"));
    var v = view(1, 0, nt, 17, "DA DK DQ HA HK HQ CA CK", "", SpecialFriend.NONE, NoFriend.INSTANCE,
        List.of(a, b), List.of(p(0, "SJ")));
    assertEquals(Suit.CLUB, ((StandardCard) policy.chooseForContractTrial(v).card()).suit());
    assertEquals(Suit.CLUB, ((StandardCard) policy.choose(v).card()).suit());
  }

  @Test
  void oppositionDoesNotLeadBlockedDeclaredNoTrumpPrimaryForPointPressure() {
    String own = "C7 C10 CJ DQ";
    var last = row(6, Trump.NO_TRUMP, p(0, "D2"), p(1, "DA"), p(2, "D3"), p(3, "D4"), p(4, "D5"));
    var h =
        List.of(
            row(1, Trump.NO_TRUMP, p(0, "HA"), p(1, "H2"), p(2, "H3"), p(3, "H4"), p(4, "H5")),
            row(2, Trump.NO_TRUMP, p(0, "HK"), p(1, "H6"), p(2, "H7"), p(3, "H8"), p(4, "H9")),
            row(3, Trump.NO_TRUMP, p(0, "HQ"), p(1, "H10"), p(2, "HJ"), p(3, "D7"), p(4, "D6")),
            row(4, Trump.NO_TRUMP, p(0, "SK"), p(1, "S6"), p(2, "S7"), p(3, "S8"), p(4, "S9")),
            row(5, Trump.NO_TRUMP, p(0, "SA"), p(1, "S2"), p(2, "S3"), p(3, "JK"), p(4, "S5")),
            last);
    var v =
        withPriorContract(
            view(
                1,
                0,
                Trump.NO_TRUMP,
                17,
                own,
                "",
                SpecialFriend.NONE,
                NoFriend.INSTANCE,
                h,
                List.of()),
            new Bid(16, Trump.CLUB));
    assertNotEquals(Suit.CLUB, ((StandardCard) policy.choose(v).card()).suit());
  }

  @Test
  void doesNotSpendJokerJustToAvoidTheOnlyOrdinarySuit() {
    String own = "C7 C10 CJ JK";
    var last = row(6, Trump.NO_TRUMP, p(0, "D2"), p(1, "DA"), p(2, "D3"), p(3, "D4"), p(4, "D5"));
    var h =
        List.of(
            row(1, Trump.NO_TRUMP, p(0, "HA"), p(1, "H2"), p(2, "H3"), p(3, "H4"), p(4, "H5")),
            row(2, Trump.NO_TRUMP, p(0, "HK"), p(1, "H6"), p(2, "H7"), p(3, "H8"), p(4, "H9")),
            row(3, Trump.NO_TRUMP, p(0, "HQ"), p(1, "H10"), p(2, "HJ"), p(3, "D7"), p(4, "D6")),
            row(4, Trump.NO_TRUMP, p(0, "SK"), p(1, "S6"), p(2, "S7"), p(3, "S8"), p(4, "S9")),
            row(5, Trump.NO_TRUMP, p(0, "SA"), p(1, "S2"), p(2, "S3"), p(3, "S4"), p(4, "S5")),
            last);
    var v =
        withPriorContract(
            view(
                1,
                0,
                Trump.NO_TRUMP,
                17,
                own,
                "",
                SpecialFriend.NONE,
                NoFriend.INSTANCE,
                h,
                List.of()),
            new Bid(16, Trump.CLUB));
    assertTrue(policy.choose(v).card() instanceof StandardCard);
  }

  @Test
  void repeatsTheSuitWhereDeclarerPubliclyShowedVoid() {
    var v = afterDiamondRound("D8 C10 CJ CQ S2 S7 H2 H3", "H7");
    assertTrue(new PlayFacts(v).cards().isVoid(v.context().declarer(), Suit.DIAMOND));
    assertEquals(card("D8"), policy.choose(v).card());
  }

  @Test
  void doesNotAssumeVoidWhenDeclarerCouldFollow() {
    var v = afterDiamondRound("D8 C10 CJ CQ S2 S7 H2 H3", "D7");
    assertFalse(new PlayFacts(v).cards().isVoid(v.context().declarer(), Suit.DIAMOND));
    assertNotEquals(card("D8"), policy.choose(v).card());
  }

  @Test
  void keepsAttackingTheLastSuitWhenBothVoidsArePublic() {
    var previous = afterDiamondRound("D8 C10 CJ CQ S2 S7 H2 H3", "H7");
    var history = new java.util.ArrayList<>(previous.context().history());
    history.add(row(3, Trump.NO_TRUMP, p(1, "HA"), p(2, "H4"), p(3, "H5"), p(4, "H6"), p(0, "C8")));
    var v = view(1, 0, Trump.NO_TRUMP, 16, "D8 H9 C10 CJ CQ S2 S7", "",
        SpecialFriend.NONE, NoFriend.INSTANCE, history, List.of());
    assertEquals(card("H9"), policy.choose(v).card());
  }

  @Test
  void cashesASecuredPointBeforeOpeningTheVoid() {
    var v = afterDiamondRound("D8 HK SA JK C10 CQ S2 S7", "HA");
    assertEquals(card("HK"), policy.choose(v).card());
  }

  private static mighty.game.observation.View afterDiamondRound(String hand, String declarerCard) {
    var first = row(1, Trump.NO_TRUMP, p(0, "C4"), p(1, "CA"), p(2, "C5"), p(3, "C6"), p(4, "C7"));
    var second = row(2, Trump.NO_TRUMP, p(1, "DA"), p(2, "D2"), p(3, "D4"), p(4, "D5"),
        p(0, declarerCard));
    return view(1, 0, Trump.NO_TRUMP, 16, hand, "", SpecialFriend.NONE, NoFriend.INSTANCE,
        List.of(first, second), List.of());
  }
}
