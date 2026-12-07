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
        countedHistory(
            Trump.HEART,
            "HA DA",
            "C2 C3 C4",
            "SA JK H2 H3 H4 H5 H6 H7 H8 H9 H10 HJ HQ HK",
            "D2 D3 C5 C6",
            List.of(),
            last);
    var v =
        view(
            1,
            0,
            Trump.HEART,
            16,
            "HA DA",
            "",
            new CardFriend(card("SA")),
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
