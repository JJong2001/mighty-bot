package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.friend.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class OppositionStripControlTest {
  @Test
  void publicShortHoldingEvidenceCanSupportStrippingWithoutAnExplicitVoid() {
    var seven = row(7, Trump.HEART, p(3, "H3"), p(4, "SA"), p(0, "H2"), p(1, "HA"), p(2, "CJ"));
    var eight = row(8, Trump.HEART, p(4, "D2"), p(0, "DA"), p(1, "D3"), p(2, "D4"), p(3, "D5"));
    // 카운팅 픽스처: 앞의 6구에서 나머지 기루와 조커가 공개 소모됐다고 가정합니다.
    var h =
        new ArrayList<>(
            countedHistory(
                Trump.HEART,
                "HK C2 SA HA",
                "D7 D8 D9",
                "JK H3 H4 H5 H7 H8 H9 H10 HJ HQ",
                "H6 S2 S3 S4 H2 H3 CJ D2 D3 DA D4 D5",
                List.of(),
                null));
    h.add(seven);
    h.add(eight);
    var v =
        view(
            0,
            3,
            Trump.HEART,
            16,
            "HK C2",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(4)),
            h,
            List.of());
    var f = new PlayFacts(v);
    var trump = new TrumpControl(v, f);
    assertFalse(f.cards().isVoid(new Seat(1), Suit.HEART));
    assertTrue(f.locations().possibleHolders(card("H6")).contains(new Seat(3)));
    assertTrue(
        trump.canStripDeclarer(p(0, "HK").action()),
        () ->
            f.locations().possibleHolders(card("H6"))
                + " "
                + f.cards().trumps().ownerProbabilities((StandardCard) card("H6"), f));
    assertEquals(card("HK"), new RulePlayPolicy().choose(v).card());
  }

  @Test
  void anotherOppositionPlayersDeepTrumpRemainsAReasonNotToStrip() {
    var h =
        List.of(
            row(1, Trump.HEART, p(3, "C3"), p(4, "SA"), p(0, "HA"), p(1, "JK"), p(2, "C5")),
            row(2, Trump.HEART, p(4, "D6"), p(0, "DA"), p(1, "D7"), p(2, "D8"), p(3, "D9")));
    var v =
        view(
            0,
            3,
            Trump.HEART,
            16,
            "HK HQ HJ H10 H9 H8 D2 S2",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(4)),
            h,
            List.of());
    var f = new PlayFacts(v);
    assertTrue(
        f.locations().countRange(new Seat(1), Suit.HEART).maximum() > 1
            || f.locations().countRange(new Seat(2), Suit.HEART).maximum() > 1);
    assertFalse(new TrumpControl(v, f).canStripDeclarer(p(0, "HK").action()));
  }
  @Test
  void unresolvedMightyOrOpposingJokerStopsAReverseSweep() {
    assertFalse(specialSweep("HK C2", "SA", "JK", "S2"));
    assertFalse(specialSweep("HK C2", "JK", "SA", "S2"));
  }

  @Test
  void anOwnedJokerDoesNotPreventAControlledReverseSweep() {
    assertTrue(specialSweep("HK JK", "SA", "S2", "C2"));
  }

  private static boolean specialSweep(String hand, String used, String outsideSpecial, String other) {
    var seven = row(7, Trump.HEART, p(3, "H3"), p(4, "C9"), p(0, "H2"), p(1, "HA"), p(2, "CJ"));
    var eight = row(8, Trump.HEART, p(4, "D2"), p(0, "DA"), p(1, "D3"), p(2, "D4"), p(3, "D5"));
    var h = new ArrayList<>(countedHistory(Trump.HEART, hand+" HA C9", "D7 D8 D9",
        used+" H4 H5 H7 H8 H9 H10 HJ HQ",
        "H6 S3 S4 H2 H3 CJ D2 D3 DA D4 D5 "+outsideSpecial+" "+other,
        List.of(), null));
    h.add(seven);
    h.add(eight);
    var v = view(0, 3, Trump.HEART, 16, hand, "", SpecialFriend.NONE, NoFriend.INSTANCE,
        h, List.of());
    var f = new PlayFacts(v);
    return new TrumpControl(v,f).oppositionSweep(f.legalActions()).isPresent();
  }

}