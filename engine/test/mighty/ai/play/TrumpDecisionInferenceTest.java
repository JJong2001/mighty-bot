package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.game.trick.PublicTrick;
import mighty.model.*;
import org.junit.jupiter.api.Test;

/** 사용자 원본이 아닌, 공개 진행과 행동자 패만으로 구성한 A~E 가정 재현입니다. */
class TrumpDecisionInferenceTest {
  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test
  void deepTrumpGuardCanDeclineOverruff() {
    var v = guardView(16, "SK S2 S3 S4 D2 D3");
    assertEquals(card("D2"), policy.choose(v).card());
  }

  @Test
  void takesDeepGuardWhenCaptureDefeatsContractNow() {
    assertEquals(card("SK"), policy.choose(guardView(17, "SK S2 S3 S4 D2 D3")).card());
  }

  @Test
  void shallowGuardStillCapturesInsteadOfBlindlyWaiting() {
    assertEquals(card("SK"), policy.choose(guardView(16, "SK S2 C7 C8 D2 D3")).card());
  }















  @Test
  void feedsSideGuardWhenDeclarerHasNoSideCardsLeft() {
    assertEquals(card("DK"), policy.choose(lastSide(true)).card());
  }

  @Test
  void mayKeepSideGuardWhenDeclarerCanStillHoldThatSuit() {
    assertEquals(card("D2"), policy.choose(lastSide(false)).card());
  }







  @Test
  void exactTrumpRangeIsDifferentFromAPossibleLastSide() {
    var confirmed = lastSide(true);
    assertEquals(
        0,
        new PlayFacts(confirmed).locations().remainingResources(new Seat(0)).nonTrumps().maximum());
    var possible = lastSide(false);
    assertTrue(
        new PlayFacts(possible).locations().remainingResources(new Seat(0)).nonTrumps().maximum()
            > 0);
  }













  private static View guardView(int points, String own) {
    var h =
        List.of(
            row(1, Trump.SPADE, p(0, "CA"), p(1, "C3"), p(2, "C4"), p(3, "C5"), p(4, "C6")),
            row(2, Trump.SPADE, p(0, "S8"), p(1, "S5"), p(2, "SA"), p(3, "S6"), p(4, "S7")),
            row(3, Trump.SPADE, p(2, "D4"), p(3, "DA"), p(4, "D5"), p(0, "D6"), p(1, "D7")),
            row(
                4,
                Trump.SPADE,
                new mighty.game.trick.PublicPlay(
                    new Seat(3), new mighty.game.action.JokerLead(Suit.HEART)),
                p(4, "H3"),
                p(0, "H4"),
                p(1, "H5"),
                p(2, "H6")));
    return view(
        1,
        0,
        Trump.SPADE,
        points,
        own,
        "",
        new CardFriend(card("D5")),
        new RevealedFriend(new Seat(4)),
        h,
        List.of(p(3, "H2"), p(4, "C2"), p(0, "SJ")));
  }





  private static View lastSide(boolean confirmed) {
    var h =
        List.of(
            row(1, Trump.HEART, p(0, "DQ"), p(1, "D6"), p(2, "D7"), p(3, "D8"), p(4, "D9")),
            row(2, Trump.HEART, p(0, "HK"), p(1, "HJ"), p(2, "C8"), p(3, "H10"), p(4, "C9")),
            row(
                3,
                Trump.HEART,
                p(0, "HA"),
                p(1, confirmed ? "C10" : "H2"),
                p(2, "CJ"),
                p(3, "CQ"),
                p(4, "D10")));
    return view(
        3,
        0,
        Trump.HEART,
        16,
        "DK D2 C2 C6 S2 S3 S4",
        "",
        SpecialFriend.NONE,
        NoFriend.INSTANCE,
        h,
        List.of(p(0, "D4"), p(1, "D5"), p(2, "DA")));
  }
}
