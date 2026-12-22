package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.*;
import mighty.game.friend.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class PointCaptureRegressionTest {
  @Test
  void collectsAnAdditionalPointWithoutSpendingTheRemainingHighDefense() {
    // 원본의 초구 세부 카드는 미제공: 야당이 클로버8을 버렸다고 가정해 2구의 9장을 구성합니다.
    var history =
        List.of(row(1, Trump.HEART, p(2, "C2"), p(3, "C3"), p(4, "C8"), p(0, "SA"), p(1, "C4")));
    var v =
        view(
            4,
            2,
            Trump.HEART,
            16,
            "S2 D2 D9 DA CA H4 H10 HQ HA",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(0)),
            history,
            List.of(p(0, "H6"), p(1, "H7"), p(2, "H2"), p(3, "H3")));
    var traces = new ArrayList<TurnTrace>();
    var decision = new RulePlayPolicy().recommend(v, traces::add);
    assertEquals(card("H10"), decision.action().card(), decision.reason());
    assertTrue(new PlayFacts(v).isSecured(p(4, "H10")));
    assertEquals(decision.action(), new RulePlayPolicy().choose(v));
    assertFalse(traces.isEmpty());
    var facts = new PlayFacts(v);
    var pass = new PlayDecision(p(4, "H4").action(), "동료 승구 아래 추종");
    assertEquals(decision.action(), facts.resources().collectAdditionalPoint(pass, facts.legalActions()).action());
  }

  @Test
  void theSamePointCaptureComparisonAppliesToASideSuitAndAnotherRank() {
    var history =
        List.of(row(1, Trump.DIAMOND, p(2, "C2"), p(3, "C3"), p(4, "C8"), p(0, "SA"), p(1, "C4")));
    var v =
        view(
            4,
            2,
            Trump.DIAMOND,
            16,
            "S2 D2 D9 DA CA H4 HJ HQ HA",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(0)),
            history,
            List.of(p(0, "H6"), p(1, "H7"), p(2, "H2"), p(3, "H3")));
    var facts = new PlayFacts(v);
    assertEquals(
        card("HJ"),
        facts
            .resources()
            .collectAdditionalPoint(
                new PlayDecision(p(4, "H4").action(), "부기루 비교"), facts.legalActions())
            .action()
            .card());
    assertTrue(Set.of(card("HJ"), card("HQ")).contains(new RulePlayPolicy().choose(v).card()));
  }

  @Test
  void anIndependentFutureTopIsNotSpentJustToOvertakeAnAlly() {
    var history =
        List.of(row(1, Trump.HEART, p(2, "C2"), p(3, "HK"), p(4, "C8"), p(0, "SA"), p(1, "HJ")));
    var v =
        view(
            4,
            2,
            Trump.HEART,
            16,
            "S2 D2 D9 DA CA H4 H10 HQ HA",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(0)),
            history,
            List.of(p(0, "H6"), p(1, "H7"), p(2, "H2"), p(3, "H3")));
    var facts = new PlayFacts(v);
    var water = new PlayDecision(p(4, "H4").action(), "수비 보존 대조");
    assertEquals(
        water.action(),
        facts.resources().collectAdditionalPoint(water, facts.legalActions()).action());
  }

  @Test
  void pointOvertakingIsNotForcedWhenAnEnemyCanStillReverseIt() {
    var history =
        List.of(row(1, Trump.HEART, p(2, "C2"), p(3, "C8"), p(4, "C3"), p(0, "SA"), p(1, "C4")));
    var v =
        view(
            3,
            2,
            Trump.HEART,
            16,
            "S2 D2 D9 DA CA H4 H10 HQ HA",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(0)),
            history,
            List.of(p(0, "H6"), p(1, "H7"), p(2, "H2")));
    var facts = new PlayFacts(v);
    var water = new PlayDecision(p(3, "H4").action(), "뒷자리 역전 대조");
    assertFalse(facts.isSecured(p(3, "H10")));
    assertEquals(
        water.action(),
        facts.resources().collectAdditionalPoint(water, facts.legalActions()).action());
  }

  @Test
  void independentSideTopConsumptionHasMoreControlCostThanDiscardingWater() {
    var history =
        List.of(
            row(1, Trump.HEART, p(0, "C2"), p(1, "SA"), p(2, "C3"), p(3, "C4"), p(4, "C5")),
            row(2, Trump.HEART, p(1, "S6"), p(2, "S7"), p(3, "S8"), p(4, "S9"), p(0, "SK")));
    var v =
        view(
            4,
            0,
            Trump.HEART,
            16,
            "CA CK CQ S3 S4 H2 H3 H4",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            history,
            List.of(p(0, "D2"), p(1, "S2"), p(2, "DA"), p(3, "D3")));
    var resources = new PlayFacts(v).resources();
    assertTrue(
        resources.controlLoss(p(4, "CA").action()) > resources.controlLoss(p(4, "S3").action()));
  }

  @Test
  void declarerAlsoComparesAnAdditionalPointAgainstPassingUnderTheFriend() {
    var first = row(1, Trump.HEART, p(4, "C2"), p(0, "SA"), p(1, "C3"), p(2, "C4"), p(3, "C5"));
    var v =
        view(
            4,
            4,
            Trump.HEART,
            16,
            "S2 D2 D9 DA CA H4 H10 HQ HA",
            "C6 D6 S6",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(0)),
            List.of(first),
            List.of(p(0, "H7"), p(1, "H6"), p(2, "H2"), p(3, "H3")));
    var facts = new PlayFacts(v);
    var choice =
        facts
            .resources()
            .collectAdditionalPoint(
                new PlayDecision(p(4, "H4").action(), "프렌드 아래 흘리기"), facts.legalActions());
    assertEquals(card("H10"), choice.action().card());
    assertEquals(card("H10"), new RulePlayPolicy().choose(v).card());
  }
}
