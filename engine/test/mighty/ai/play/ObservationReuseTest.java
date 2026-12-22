package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.*;
import mighty.game.friend.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class ObservationReuseTest {
  @Test
  void repeatedCandidateMetricsAreMeasured() {
    var v =
        view(
            4,
            0,
            Trump.NO_TRUMP,
            17,
            "H9 H10 D2 D3 C2 C3 CJ S2 S3",
            "",
            new CardFriend(card("CJ")),
            mighty.game.friend.UnrevealedFriend.INSTANCE,
            List.of(
                row(1, Trump.NO_TRUMP, p(0, "SA"), p(1, "S5"), p(2, "S6"), p(3, "S7"), p(4, "S4"))),
            List.of(p(0, "H2"), p(1, "H3"), p(2, "H4"), p(3, "H5")));
    var facts = new PlayFacts(v);
    var resources = facts.resources();
    var candidate = p(4, "H9").action();
    int loss = resources.controlLoss(candidate);
    int exposed = resources.forcedPointExposure(candidate);
    for (int i = 0; i < 39; i++) {
      assertEquals(loss, resources.controlLoss(candidate));
      assertEquals(exposed, resources.forcedPointExposure(candidate));
    }
    assertEquals(8, resources.protectionComputations());
    assertEquals(1, resources.exposureComputations());
    assertSame(resources, facts.resources());
    var first = SuitDevelopment.analyze(v, facts, Suit.HEART);
    for (int i = 0; i < 40; i++) assertSame(first, SuitDevelopment.analyze(v, facts, Suit.HEART));
    assertEquals(1, facts.developmentComputations());
    var uncached = new PlayFacts(v, false).resources();
    for (int i = 0; i < 40; i++) {
      assertEquals(loss, uncached.controlLoss(candidate));
      assertEquals(exposed, uncached.forcedPointExposure(candidate));
    }
    assertEquals(320, uncached.protectionComputations());
    assertEquals(40, uncached.exposureComputations());
    assertEquals(new RulePlayPolicy(false).choose(v), new RulePlayPolicy(true).choose(v));
    assertNotSame(resources, new PlayFacts(v).resources());
    var traced = new ArrayList<TurnTrace>();
    assertEquals(
        new RulePlayPolicy(false).choose(v),
        new RulePlayPolicy().recommend(v, traced::add).action());
    assertEquals(1, traced.size());
    System.out.println(
        "보호 계산="
            + resources.protectionComputations()
            + ", 점수 노출 계산="
            + resources.exposureComputations());
  }

  @Test
  void privateBuriedCardsAndDifferentObservationsNeverShareResourceResults() {
    var history =
        List.of(row(1, Trump.NO_TRUMP, p(4, "S4"), p(0, "SA"), p(1, "S5"), p(2, "S6"), p(3, "S7")));
    var current = List.of(p(0, "C5"), p(1, "C6"), p(2, "C7"), p(3, "C8"));
    var friend = new CardFriend(card("CA"));
    var status = mighty.game.friend.UnrevealedFriend.INSTANCE;
    var safe =
        view(
            4,
            4,
            Trump.NO_TRUMP,
            17,
            "HK H2 S8 S9 S10 D2 D3 S2 S3",
            "HA D7 D8",
            friend,
            status,
            history,
            current);
    var blocked =
        view(
            4,
            4,
            Trump.NO_TRUMP,
            17,
            "HK H2 S8 S9 S10 D2 D3 S2 S3",
            "H7 D7 D8",
            friend,
            status,
            history,
            current);
    var a = new PlayFacts(safe);
    var b = new PlayFacts(blocked);
    var discard = p(4, "H2").action();
    assertTrue(a.legalActions().contains(discard));
    assertTrue(b.legalActions().contains(discard));
    assertEquals(0, a.resources().forcedPointExposure(discard));
    assertEquals(1, b.resources().forcedPointExposure(discard));
    assertNotSame(a.resources(), b.resources());
    assertThrows(
        IllegalArgumentException.class, () -> SuitDevelopment.analyze(blocked, a, Suit.HEART));
  }

  @Test
  void policyAndTraceRemainEqualAcrossRolesAndFollowingPositions() {
    for (int declarer : List.of(0, 1, 4)) {
      var v =
          view(
              4,
              declarer,
              Trump.NO_TRUMP,
              17,
              "H9 H10 D2 D3 C2 C3 CJ S2 S3",
              declarer == 4 ? "D7 D8 D9" : "",
              new CardFriend(card("SK")),
              new RevealedFriend(new Seat(2)),
              List.of(
                  row(1, Trump.NO_TRUMP,
                      java.util.stream.IntStream.range(0, 5)
                          .map(offset -> (declarer + offset) % 5)
                          .mapToObj(seat -> p(seat, List.of("SA", "S5", "SK", "S7", "S4").get(seat)))
                          .toArray(mighty.game.trick.PublicPlay[]::new))),
              List.of(p(0, "H2"), p(1, "H3"), p(2, "H4"), p(3, "H5")));
      var without = new RulePlayPolicy(false).choose(v);
      var traces = new ArrayList<TurnTrace>();
      assertEquals(without, new RulePlayPolicy(true).choose(v));
      assertEquals(without, new RulePlayPolicy(true).recommend(v, traces::add).action());
      var facts = new PlayFacts(v);
      var selected = new PlayDecision(without, "추적 계산 재사용 대조");
      TurnTrace.collect(
          v, facts, facts.legalActions(), facts.legalActions(), () -> selected, traces::add);
      int protection = facts.resources().protectionComputations();
      int exposure = facts.resources().exposureComputations();
      TurnTrace.collect(
          v, facts, facts.legalActions(), facts.legalActions(), () -> selected, traces::add);
      assertEquals(protection, facts.resources().protectionComputations());
      assertEquals(exposure, facts.resources().exposureComputations());
    }
  }
}
