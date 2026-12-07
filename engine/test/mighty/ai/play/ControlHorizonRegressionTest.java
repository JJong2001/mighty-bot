package mighty.ai.play;

import static mighty.ai.play.ControlHorizonFixture.*;
import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.friend.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class ControlHorizonRegressionTest {
  @Test
  void aSeventhTrickLeadAlreadySeesTheThreeTrickRunAfterward() {
    var v = seventh();
    var f = new PlayFacts(v);
    for (String c : List.of("D2", "D10")) {
      var plan = f.board().planAfter(v, p(2, c).action());
      assertTrue(plan.forcedTrumpRun().isPresent());
      assertEquals(new Seat(0), plan.forcedTrumpRun().orElseThrow().owner());
      assertEquals(3, plan.forcedTrumpRun().orElseThrow().tricks());
    }
    var d =
        f.resources()
            .collectAdditionalPoint(
                new PlayDecision(p(2, "D2").action(), "마지막 사이드를 낮게 여는 후보"), f.legalActions());
    assertEquals(card("D10"), d.action().card());
  }

  @Test
  void aDifferentSuitCanKeepTheContinuationUnresolvedInsteadOfForcingASetting() {
    var v = seventh();
    var f = new PlayFacts(v);
    assertTrue(f.board().planAfter(v, p(2, "C2").action()).forcedTrumpRun().isEmpty());
    // 다이아 선출만 보고 모든 후보가 막혔다고 단정하지 않습니다.
    var d = new RulePlayPolicy().recommend(v);
    assertTrue(f.legalActions().contains(d.action()));
    assertNotEquals(card("D2"), d.action().card(), d.reason());
  }

  @Test
  void equivalentLeadingControlsCanCollectThePointWithoutAnEndgameRestriction() {
    var v =
        view(
            0,
            0,
            Trump.NO_TRUMP,
            17,
            "SA C9 C10 CJ CQ CK CA C3 C4 C5",
            "D2 D3 D4",
            new CardFriend(card("JK")),
            UnrevealedFriend.INSTANCE,
            List.of(),
            List.of());
    var f = new PlayFacts(v);
    var d =
        f.resources()
            .collectEquivalentPoint(
                new PlayDecision(p(0, "C9").action(), "같은 통제의 물패 선출"), f.legalActions());
    assertEquals(card("C10"), d.action().card());
    assertEquals(1, new RulePlayPolicy().choose(v).card().points());
  }
}
