package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.friend.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class ScoreCoverJokerTest {
  @Test
  void friendKeepsBothScoreCoversInsteadOfFeedingAnUnsecuredTop() {
    var v =
        view(
            1,
            0,
            Trump.CLUB,
            16,
            "S3 S8 S10 D5 DQ C2 C4 C6 C8",
            "",
            new CardFriend(card("S10")),
            UnrevealedFriend.INSTANCE,
            List.of(row(1, Trump.CLUB, p(0, "HK"), p(1, "H2"), p(2, "H3"), p(3, "H4"), p(4, "H5"))),
            List.of(p(0, "HA")));
    var d = new RulePlayPolicy().recommend(v);
    assertEquals(card("S3"), d.action().card(), d.reason());
  }

  @Test
  void noJokerOutsideAllowsPointSupport() {
    var v =
        view(
            1,
            0,
            Trump.CLUB,
            16,
            "S3 S8 ST D5 DQ C2 C4 C6 JK",
            "",
            new CardFriend(card("ST")),
            UnrevealedFriend.INSTANCE,
            List.of(row(1, Trump.CLUB, p(0, "HK"), p(1, "H2"), p(2, "H3"), p(3, "H4"), p(4, "H5"))),
            List.of(p(0, "HA")));
    var d = new RulePlayPolicy().recommend(v);
    assertEquals(1, d.action().card().points(), d.reason());
  }

  @Test
  void lastSeatCanSupportPointsWithJokerStillUnseen() {
    var v =
        view(
            4,
            0,
            Trump.CLUB,
            16,
            "S3 S8 ST D5 DQ C2 C4 C6 C8",
            "",
            new CardFriend(card("ST")),
            UnrevealedFriend.INSTANCE,
            List.of(row(1, Trump.CLUB, p(0, "HK"), p(1, "H2"), p(2, "H3"), p(3, "H4"), p(4, "H5"))),
            List.of(p(0, "HA"), p(1, "H6"), p(2, "H7"), p(3, "H8")));
    var d = new RulePlayPolicy().recommend(v);
    assertEquals(1, d.action().card().points(), d.reason());
  }

  @Test
  void coverLossIsSharedAcrossRolesAndSuits() {
    for (int self : List.of(0, 1, 2)) {
      var selection = new CardFriend(card(self == 1 ? "CT" : "CQ"));
      var v =
          view(
              self,
              0,
              Trump.HEART,
              16,
              "C3 C8 CT D5 DQ H2 H4 H6 H8",
              self == 0 ? "S6 S7 S8" : "",
              selection,
              UnrevealedFriend.INSTANCE,
              List.of(
                  row(1, Trump.HEART, p(0, "D6"), p(1, "D7"), p(2, "D8"), p(3, "D9"), p(4, "DA"))),
              self == 0
                  ? List.of(p(4, "SA"))
                  : self == 1
                      ? List.of(p(4, "SA"), p(0, "S9"))
                      : List.of(p(4, "SA"), p(0, "S9"), p(1, "ST")));
      var f = new PlayFacts(v);
      var c =
          f.legalActions().stream()
              .filter(a -> a.card().equals(card("C3")))
              .findFirst()
              .orElseThrow();
      var d =
          f.legalActions().stream()
              .filter(a -> a.card().equals(card("D5")))
              .findFirst()
              .orElseThrow();
      assertTrue(f.resources().forcedPointExposure(c) < f.resources().forcedPointExposure(d));
    }
  }

  @Test
  void coverRatherThanNumericalRankChoosesTheWater() {
    var v =
        view(
            1,
            0,
            Trump.CLUB,
            16,
            "S7 S8 ST D2 DQ C2 C4 C6 C8",
            "",
            new CardFriend(card("ST")),
            UnrevealedFriend.INSTANCE,
            List.of(row(1, Trump.CLUB, p(0, "HK"), p(1, "H2"), p(2, "H3"), p(3, "H4"), p(4, "H5"))),
            List.of(p(0, "HA")));
    var traces = new ArrayList<TurnTrace>();
    var d = new RulePlayPolicy().recommend(v, traces::add);
    assertEquals(card("S7"), d.action().card(), d.reason());
    assertEquals(d.action(), new RulePlayPolicy().recommend(v).action());
  }
}
