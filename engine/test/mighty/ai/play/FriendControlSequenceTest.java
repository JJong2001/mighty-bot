package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.friend.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class FriendControlSequenceTest {
  @Test
  void friendDrawsEnemyTrumpsBeforeExposingSideMasters() {
    var h =
        List.of(row(1, Trump.HEART, p(0, "C2"), p(1, "SA"), p(2, "C3"), p(3, "C4"), p(4, "C5")));
    var v =
        view(
            1,
            0,
            Trump.HEART,
            16,
            "HA H2 DA DK D2 C6 C7 S2 S3",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of());
    var d = new RulePlayPolicy().recommend(v);
    assertEquals(card("HA"), d.action().card(), d.reason());
  }

  @Test
  void securedOrdinaryTrumpDoesNotRequireTheJoker() {
    var h =
        List.of(
            row(1, Trump.HEART, p(0, "CA"), p(1, "C2"), p(2, "C3"), p(3, "C4"), p(4, "SA")),
            row(2, Trump.HEART, p(4, "D2"), p(0, "DA"), p(1, "D3"), p(2, "D4"), p(3, "D5")));
    var v =
        view(
            4,
            0,
            Trump.HEART,
            16,
            "HA JK C7 DQ DK C6 S2 S3",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(4)),
            h,
            List.of(p(0, "H2"), p(1, "H3"), p(2, "H4"), p(3, "H5")));
    var d = new RulePlayPolicy().recommend(v);
    assertEquals(card("HA"), d.action().card(), d.reason());
  }

  @Test
  void noRemainingEnemyTrumpDoesNotForceATrumpMasterBeforeSideSupport() {
    var last = row(8, Trump.HEART, p(0, "S2"), p(1, "SK"), p(2, "S3"), p(3, "S4"), p(4, "S5"));
    var h =
        List.of(
            row(1, Trump.HEART, p(0, "SA"), p(1, "JK"), p(2, "S6"), p(3, "S7"), p(4, "S8")),
            row(2, Trump.HEART, p(0, "CA"), p(1, "C5"), p(2, "C6"), p(3, "C7"), p(4, "C8")),
            row(3, Trump.HEART, p(0, "CK"), p(1, "C9"), p(2, "C10"), p(3, "CJ"), p(4, "CQ")),
            row(4, Trump.HEART, p(0, "DK"), p(1, "DQ"), p(2, "DJ"), p(3, "D10"), p(4, "D9")),
            row(5, Trump.HEART, p(0, "HK"), p(1, "H2"), p(2, "H3"), p(3, "H4"), p(4, "H5")),
            row(6, Trump.HEART, p(0, "HQ"), p(1, "H6"), p(2, "H7"), p(3, "H8"), p(4, "H9")),
            row(7, Trump.HEART, p(0, "HJ"), p(1, "H10"), p(2, "D6"), p(3, "D7"), p(4, "D8")),
            last);
    var v =
        view(
            1,
            0,
            Trump.HEART,
            16,
            "HA DA",
            "",
            new CardFriend(card("SK")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of());
    var f = new PlayFacts(v);
    assertTrue(f.cards().trumps().outside().isEmpty());
    assertTrue(
        new TrumpControl(v, f).sweepBeforeSide(p(1, "DA").action(), f.legalActions()).isEmpty());
  }

  @Test
  void afterAJokerTrumpCaptureTheOrdinaryTrumpPurposeIsStillPreserved() {
    var h =
        List.of(
            row(1, Trump.HEART, p(0, "CA"), p(1, "C2"), p(2, "C3"), p(3, "C4"), p(4, "SA")),
            row(2, Trump.HEART, p(4, "D2"), p(0, "DA"), p(1, "D3"), p(2, "D4"), p(3, "D5")),
            row(3, Trump.HEART, p(0, "H2"), p(1, "H3"), p(2, "H4"), p(3, "H5"), p(4, "JK")));
    var v =
        view(
            4,
            0,
            Trump.HEART,
            16,
            "HA DK DQ C6 C7 S2 S3",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(4)),
            h,
            List.of());
    assertEquals(card("HA"), new RulePlayPolicy().choose(v).card());
  }
}
