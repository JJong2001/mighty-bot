package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.*;
import mighty.game.action.JokerLead;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.game.trick.PublicPlay;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class DevelopmentRecoveryTest {
  @Test
  void jokerRecoveryRemainsCallVulnerableUntilGunIsAccountedFor() {
    var unsafe = position("HK H2 H3 H4 CA JK D2 D3 S2");
    var f = new PlayFacts(unsafe);
    var plan = SuitDevelopment.analyze(unsafe, f, Suit.HEART);
    var recovery = ControlRecoveryPlan.development(unsafe, f, plan, card("CA"));
    assertTrue(recovery.routes().stream().anyMatch(r -> r.card() instanceof Joker));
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
    if (actual instanceof JokerLead lead)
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
    assertTrue(recovery.routes().stream().anyMatch(r -> r.card().equals(card("CA"))));
    assertTrue(
        recovery.routes().stream()
            .filter(r -> r.card().equals(card("CA")))
            .allMatch(ControlRecoveryPlan.RecoveryRoute::needsReturn));
  }

  @Test
  void drawsTheOpposingTrumpWhenAnotherTrumpRemainsForRecovery() {
    var trump = Trump.SPADE;
    var v =
        view(
            2,
            2,
            trump,
            16,
            "HQ H6 S7 SQ H7",
            "H4 H9 C4",
            new CardFriend(card("JK")),
            new RevealedFriend(new Seat(3)),
            List.of(
                row(1, trump, p(2, "DA"), p(3, "D10"), p(4, "D3"), p(0, "D4"), p(1, "D8")),
                row(2, trump, p(2, "S3"), p(3, "JK"), p(4, "S2"), p(0, "S5"), p(1, "S10")),
                row(3, trump, p(3, "SK"), p(4, "S8"), p(0, "D5"), p(1, "H3"), p(2, "S4")),
                row(4, trump, p(3, "C3"), p(4, "C7"), p(0, "CJ"), p(1, "CA"), p(2, "S6")),
                row(5, trump, p(2, "SA"), p(3, "DQ"), p(4, "S9"), p(0, "C5"), p(1, "H5"))),
            List.of());
    assertEquals(card("SQ"), new RulePlayPolicy().choose(v).card());
  }

  @Test
  void keepsTheLastTrumpForRecoveryEvenWhenItCouldDrawTheOpposingTrump() {
    var trump = Trump.SPADE;
    var v =
        view(
            0,
            0,
            trump,
            16,
            "S10 C3 CQ",
            "DJ D3 HQ",
            new CardFriend(card("DA")),
            new RevealedFriend(new Seat(4)),
            List.of(
                row(1, trump, p(0, "C7"), p(1, "CK"), p(2, "C2"), p(3, "C5"), p(4, "DA")),
                row(2, trump, p(4, "SK"), p(0, "S5"), p(1, "JK"), p(2, "S6"), p(3, "SJ")),
                row(3, trump, p(1, "D2"), p(2, "D6"), p(3, "DK"), p(4, "D4"), p(0, "H10")),
                row(4, trump, p(3, "HJ"), p(4, "H2"), p(0, "H9"), p(1, "HK"), p(2, "H3")),
                row(5, trump, p(1, "H4"), p(2, "HA"), p(3, "CJ"), p(4, "H7"), p(0, "S7")),
                row(6, trump, p(0, "SA"), p(1, "S4"), p(2, "C4"), p(3, "S2"), p(4, "S3")),
                row(7, trump, p(0, "SQ"), p(1, "S8"), p(2, "H6"), p(3, "D5"), p(4, "C10"))),
            List.of());
    assertEquals(card("C3"), new RulePlayPolicy().choose(v).card());
  }

  @Test
  void keepsTheTopTrumpWhenTheOutstandingTrumpIsMoreLikelyWithFriend() {
    var trump = Trump.SPADE;
    var v =
        view(
            0,
            0,
            trump,
            15,
            "D4 SQ D9 C2 D10 S3",
            "C5 H8 CJ",
            new CardFriend(card("DA")),
            new RevealedFriend(new Seat(4)),
            List.of(
                row(1, trump, p(0, "D3"), p(1, "DQ"), p(2, "D6"), p(3, "D5"), p(4, "DA")),
                row(
                    2,
                    trump,
                    new PublicPlay(new Seat(4), new JokerLead(Suit.SPADE)),
                    p(0, "SJ"),
                    p(1, "S9"),
                    p(2, "S5"),
                    p(3, "S4")),
                row(3, trump, p(4, "SK"), p(0, "S2"), p(1, "C8"), p(2, "C4"), p(3, "S6")),
                row(4, trump, p(4, "S8"), p(0, "SA"), p(1, "C7"), p(2, "H2"), p(3, "S10"))),
            List.of());
    assertEquals(card("D4"), new RulePlayPolicy().choose(v).card());
  }

  @Test
  void declarerCanProcessALosingPointThroughKnownFriendRuff() {
    var h =
        List.of(
            row(1, Trump.SPADE, p(0, "C10"), p(1, "JK"), p(2, "C5"), p(3, "C7"), p(4, "C8")),
            row(2, Trump.SPADE, p(0, "SA"), p(1, "S2"), p(2, "S9"), p(3, "D3"), p(4, "D4")),
            row(3, Trump.SPADE, p(0, "H2"), p(1, "S7"), p(2, "H3"), p(3, "H4"), p(4, "H5")),
            row(4, Trump.SPADE, p(1, "S8"), p(2, "C2"), p(3, "C9"), p(4, "C4"), p(0, "DA")));
    var v =
        view(
            0,
            0,
            Trump.SPADE,
            16,
            "HJ H6 H8 CA C6 DQ",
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
