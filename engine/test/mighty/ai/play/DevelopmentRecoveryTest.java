package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.*;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class DevelopmentRecoveryTest {
  @Test
  void jokerRecoveryRemainsCallVulnerableUntilGunIsAccountedFor() {
    var unsafe = position("HK H2 H3 H4 CA JK D2 D3 S2");
    var f = new PlayFacts(unsafe);
    var plan = SuitDevelopment.analyze(unsafe, f, Suit.HEART);
    var recovery = ControlRecoveryPlan.development(unsafe, f, plan, card("CA"));
    assertTrue(
        recovery.routes().stream()
            .filter(r -> r.card() instanceof Joker)
            .allMatch(ControlRecoveryPlan.RecoveryRoute::callVulnerable));
    assertFalse(recovery.hasUsableRoute());
    var safe = position("HK H2 H3 H4 CA JK D2 D3 C3");
    var sf = new PlayFacts(safe);
    assertTrue(
        ControlRecoveryPlan.development(
                safe, sf, SuitDevelopment.analyze(safe, sf, Suit.HEART), card("CA"))
            .hasUsableRoute());
  }

  @Test
  void keepReturnAceWhenItIsTheOnlyUsableRouteToDevelopedCards() {
    var v = position("HK H2 H3 H4 CA JK D2 D3 S2");
    var f = new PlayFacts(v);
    var chosen = new PlayDecision(p(0, "CA").action(), "검사 후보");
    var corrected =
        ControlRecoveryPlan.preserveDevelopmentRecovery(v, f, f.legalActions(), chosen)
            .orElseThrow();
    assertEquals(card("H2"), corrected.action().card());
    var actual = new RulePlayPolicy().choose(v);
    assertNotEquals(card("CA"), actual.card());
    if (actual instanceof mighty.game.action.JokerLead lead)
      assertEquals(Suit.HEART, lead.declaredSuit());
    else assertEquals(card("H2"), actual.card());
  }

  @Test
  void noDevelopmentDoesNotJustifySavingAceIndefinitely() {
    var v = position("HK CA JK D2 D3 D4 S2 S3 S4");
    var f = new PlayFacts(v);
    assertTrue(
        ControlRecoveryPlan.preserveDevelopmentRecovery(
                v, f, f.legalActions(), new PlayDecision(p(0, "CA").action(), "검사 후보"))
            .isEmpty());
  }

  @Test
  void ordinaryAceReturnIsConditionalRatherThanGuaranteed() {
    var v = position("HK H2 H3 H4 CA JK D2 D3 S2");
    var f = new PlayFacts(v);
    var recovery =
        ControlRecoveryPlan.development(
            v, f, SuitDevelopment.analyze(v, f, Suit.HEART), card("H2"));
    assertTrue(
        recovery.routes().stream()
            .filter(r -> r.card().equals(card("CA")))
            .allMatch(ControlRecoveryPlan.RecoveryRoute::needsReturn));
  }

  @Test
  void declarerCanProcessALosingPointThroughKnownFriendRuff() {
    var h =
        List.of(
            row(1, Trump.SPADE, p(0, "SA"), p(1, "S2"), p(2, "JK"), p(3, "D3"), p(4, "D4")),
            row(2, Trump.SPADE, p(0, "H2"), p(1, "S7"), p(2, "H3"), p(3, "H4"), p(4, "H5")),
            row(3, Trump.SPADE, p(1, "S8"), p(2, "C2"), p(3, "C3"), p(4, "C4"), p(0, "DA")));
    var v =
        view(
            0,
            0,
            Trump.SPADE,
            16,
            "HJ H6 H8 CA C6 DQ D6",
            "S3 S4 S5",
            new CardFriend(card("S2")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of());
    var f = new PlayFacts(v);
    assertTrue(f.locations().remainingResources(new Seat(1)).trumps().minimum() > 0);
    assertEquals(
        CardLocationInference.VoidEvidence.OBSERVED,
        f.locations().voidEvidence(new Seat(1), Suit.HEART));
    var opportunity =
        new TrickContinuation(v, f).alliedLeadAfter(p(0, "HJ").action()).orElseThrow();
    assertTrue(opportunity.ruff());
    assertEquals(card("HJ"), new RulePlayPolicy().choose(v).card());
  }

  private static View position(String hand) {
    return view(
        0,
        0,
        Trump.NO_TRUMP,
        16,
        hand,
        "D6 D7 D8",
        new CardFriend(card("S5")),
        new RevealedFriend(new Seat(1)),
        List.of(row(1, Trump.NO_TRUMP, p(0, "SA"), p(1, "S5"), p(2, "S6"), p(3, "S7"), p(4, "S8"))),
        List.of());
  }
}
