package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.*;
import mighty.game.friend.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class OppositionJokerOpportunityTest {
  @Test
  void oppositionTakesSupportedJokerEvenIfAnAllyBehindCouldHaveMighty() {
    var h =
        List.of(
            row(1, Trump.HEART, p(0, "C2"), p(1, "CA"), p(2, "C3"), p(3, "C4"), p(4, "C5")),
            row(2, Trump.HEART, p(1, "D4"), p(2, "D5"), p(3, "D6"), p(4, "D7"), p(0, "DA")));
    var v =
        view(
            2,
            0,
            Trump.HEART,
            16,
            "JK H2 H3 H4 H5 D2 S2 S3",
            "",
            new CardFriend(card("CA")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of(p(0, "HA"), p(1, "HQ")));
    var d = new RulePlayPolicy().recommend(v);
    assertEquals(Joker.INSTANCE, d.action().card(), d.reason());
  }

  @Test
  void enemyMightyBehindKeepsCaptureUncertain() {
    var h =
        List.of(
            row(1, Trump.HEART, p(0, "C2"), p(1, "C6"), p(2, "C3"), p(3, "C4"), p(4, "C5")),
            row(2, Trump.HEART, p(1, "D4"), p(2, "D5"), p(3, "D6"), p(4, "D7"), p(0, "DA")));
    var v =
        view(
            2,
            0,
            Trump.HEART,
            16,
            "JK H2 H3 H4 H5 D2 S2 S3",
            "",
            new CardFriend(card("SA")),
            UnrevealedFriend.INSTANCE,
            h,
            List.of(p(0, "HA"), p(1, "HQ")));
    var f = new PlayFacts(v);
    var j =
        f.winningActions().stream()
            .filter(a -> a.card() instanceof Joker)
            .findFirst()
            .orElseThrow();
    assertEquals(BoardInference.LeadProspect.UNRESOLVED, f.board().planAfter(v, j).leadProspect());
    assertNotEquals(Joker.INSTANCE, new RulePlayPolicy().recommend(v).action().card());
  }

  @Test
  void ordinarySideTopAlsoAllowsSupportedJokerCapture() {
    var h =
        List.of(
            row(1, Trump.HEART, p(0, "C2"), p(1, "CA"), p(2, "C3"), p(3, "C4"), p(4, "C5")),
            row(2, Trump.HEART, p(1, "D4"), p(2, "D5"), p(3, "D6"), p(4, "D7"), p(0, "DA")));
    var v =
        view(
            2,
            0,
            Trump.HEART,
            16,
            "JK H2 H3 H4 H5 D2 S2 S3",
            "",
            new CardFriend(card("CA")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of(p(0, "SK"), p(1, "SQ")));
    var traces = new ArrayList<TurnTrace>();
    var d = new RulePlayPolicy().recommend(v, traces::add);
    assertEquals(Joker.INSTANCE, d.action().card(), d.reason());
    assertEquals(d.action(), traces.get(0).selected());
  }
}
