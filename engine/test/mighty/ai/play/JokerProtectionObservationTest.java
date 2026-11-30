package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.game.trick.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class JokerProtectionObservationTest {
  @Test
  void trumpProtectionLeavesBothPointAndLengthInterpretationsAndWaterPossible() {
    var v = observed(true, false, "C2 C3 C4 D2 D3 D4 S2 S3");
    var f = new PlayFacts(v);
    var evidence =
        f.behavior().jokerProtections().stream()
            .filter(e -> e.actor().equals(new Seat(1)))
            .findFirst()
            .orElseThrow();
    assertTrue(
        evidence
            .interpretations()
            .contains(PublicBehaviorInference.ProtectionInterpretation.LENGTH_GUARD));
    assertFalse(f.behavior().pointOnlyJokerProtection(new Seat(1), Suit.HEART));
    assertTrue(f.locations().possibleHolders(card("H3")).contains(new Seat(1)));
    assertEquals(1.0, f.locations().behavioralWeight(new Seat(1), card("H3")));
  }

  @Test
  void sidePointProtectionSuggestsNoCheapAlternativeButDoesNotExcludeIt() {
    var v = observed(false, false, "C6 C7 C8 D2 D3 D4 S2 S3");
    var f = new PlayFacts(v);
    assertTrue(f.behavior().pointOnlyJokerProtection(new Seat(1), Suit.CLUB));
    assertTrue(f.locations().possibleHolders(card("C9")).contains(new Seat(1)));
    assertTrue(f.locations().behavioralWeight(new Seat(1), card("C9")) < 1);
  }

  @Test
  void forcedJokerCallResponseIsNotVoluntaryProtection() {
    var v = observed(false, true, "C6 C7 C8 D2 D3 D4 S2 S3");
    var f = new PlayFacts(v);
    assertTrue(f.behavior().jokerProtections().isEmpty());
    assertFalse(f.locations().cheapAlternativeUnlikely(new Seat(1), Suit.CLUB));
  }

  @Test
  void observersPrivateCardsDoNotExposeActorsPrivateProtectionReason() {
    var a = observed(false, false, "C6 C7 C8 D2 D3 D4 S2 S3");
    var b = observed(false, false, "CA CK CQ D2 D3 D4 S2 S3");
    assertEquals(
        new PlayFacts(a).behavior().jokerProtections(),
        new PlayFacts(b).behavior().jokerProtections());
  }

  @Test
  void ordinaryJokerCaptureIsNotMisreadAsWaterAbsence() {
    var h =
        List.of(
            row(1, Trump.HEART, p(0, "SA"), p(1, "S2"), p(2, "S3"), p(3, "S4"), p(4, "S5")),
            row(2, Trump.HEART, p(0, "CA"), p(1, "JK"), p(2, "C2"), p(3, "C3"), p(4, "C4")));
    var v =
        view(
            1,
            0,
            Trump.HEART,
            16,
            "D2 D3 D4 D5 H2 H3 S6 S7",
            "",
            new CardFriend(card("S5")),
            new RevealedFriend(new Seat(4)),
            h,
            List.of());
    assertTrue(new PlayFacts(v).behavior().jokerProtections().isEmpty());
  }

  private static View observed(boolean trump, boolean call, String own) {
    var first = row(1, Trump.HEART, p(0, "DA"), p(1, "D5"), p(2, "H7"), p(3, "D7"), p(4, "D8"));
    String suit = trump ? "H" : "C";
    var lead =
        new PublicPlay(
            new Seat(2), new StandardPlay((StandardCard) card(suit + (call ? "3" : "2")), call));
    var second =
        row(2, Trump.HEART, lead, p(3, "SA"), p(4, suit + "4"), p(0, suit + "5"), p(1, "JK"));
    return view(
        3,
        0,
        Trump.HEART,
        16,
        own,
        "",
        new CardFriend(card("D8")),
        new RevealedFriend(new Seat(4)),
        List.of(first, second),
        List.of());
  }
}
