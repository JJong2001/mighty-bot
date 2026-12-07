package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.friend.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class DiscardDefenseResourceTest {
  @Test
  void sideCoverLossIsMeasuredInEveryContract() {
    for (var t : List.of(Trump.DIAMOND, Trump.NO_TRUMP)) {
      var h = List.of(row(1, t, p(0, "C2"), p(1, "SA"), p(2, "C3"), p(3, "C4"), p(4, "C5")));
      var v =
          view(
              4,
              0,
              t,
              16,
              "HQ H2 H3 S10 SJ SQ C10 CJ CQ",
              "",
              new CardFriend(card("SA")),
              new RevealedFriend(new Seat(1)),
              h,
              List.of(p(1, "D2"), p(2, "DA"), p(3, "D3")));
      var f = new PlayFacts(v);
      assertTrue(f.resources().controlLoss(p(4, "H2").action()) > 0, "Q 수비를 성립시키는 마지막 받침");
      var d = new RulePlayPolicy().recommend(v);
      assertFalse(Set.of(card("H2"), card("H3")).contains(d.action().card()), d.reason());
    }
  }

  @Test
  void surplusCoverIsNotReservedOnlyBecauseItIsLong() {
    var h =
        List.of(row(1, Trump.NO_TRUMP, p(0, "C2"), p(1, "SA"), p(2, "C3"), p(3, "C4"), p(4, "C5")));
    var v =
        view(
            4,
            0,
            Trump.NO_TRUMP,
            16,
            "HQ H2 H3 H5 H7 S10 S2 S3 C6",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of(p(1, "D2"), p(2, "DA"), p(3, "D3")));
    assertEquals(0, new PlayFacts(v).resources().controlLoss(p(4, "H2").action()));
  }

  @Test
  void losingTrumpDiscardKeepsItsIndependentRuffPurpose() {
    var h =
        List.of(row(1, Trump.HEART, p(0, "D2"), p(1, "SA"), p(2, "D3"), p(3, "D4"), p(4, "D5")));
    var v =
        view(
            4,
            0,
            Trump.HEART,
            16,
            "H2 D6 D7 D8 D9 S2 S3 S4 S5",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of(
                new mighty.game.trick.PublicPlay(new Seat(1), new JokerLead(Suit.CLUB)),
                p(2, "C2"),
                p(3, "C4")));
    var d = new RulePlayPolicy().recommend(v);
    assertNotEquals(card("H2"), d.action().card(), d.reason());
  }

  @Test
  void forcedSideFollowDoesNotInventAnIllegalRuffPreservationDiscard() {
    var h =
        List.of(row(1, Trump.HEART, p(0, "D2"), p(1, "SA"), p(2, "D3"), p(3, "D4"), p(4, "D5")));
    var v =
        view(
            4,
            0,
            Trump.HEART,
            16,
            "H2 C2 D7 D8 D9 S2 S3 S4 S5",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of(
                new mighty.game.trick.PublicPlay(new Seat(1), new JokerLead(Suit.CLUB)),
                p(2, "C3"),
                p(3, "C4")));
    assertEquals(card("C2"), new RulePlayPolicy().choose(v).card());
  }

  @Test
  void sideCoverAndRuffCostsUseNoOtherPlayersPrivateCards() {
    var h =
        List.of(row(1, Trump.DIAMOND, p(0, "C2"), p(1, "SA"), p(2, "C3"), p(3, "C4"), p(4, "C5")));
    var current = List.of(p(1, "D2"), p(2, "DA"), p(3, "D3"));
    var a =
        view(
            4,
            0,
            Trump.DIAMOND,
            16,
            "HQ H2 H3 S10 SJ SQ C10 CJ CQ",
            "H4 H5 H6",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            h,
            current);
    var b =
        view(
            4,
            0,
            Trump.DIAMOND,
            16,
            "HQ H2 H3 S10 SJ SQ C10 CJ CQ",
            "S4 S5 S6",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            h,
            current);
    assertEquals(new RulePlayPolicy().choose(a), new RulePlayPolicy().choose(b));
    assertEquals(
        new PlayFacts(a).resources().controlLoss(p(4, "H2").action()),
        new PlayFacts(b).resources().controlLoss(p(4, "H2").action()));
  }

  @Test
  void noSideVoidDoesNotGiveALowTrumpAnInventedImmediateRuffValue() {
    var h =
        List.of(row(1, Trump.HEART, p(0, "D2"), p(1, "SA"), p(2, "D3"), p(3, "D4"), p(4, "D5")));
    var v =
        view(
            4,
            0,
            Trump.HEART,
            16,
            "H2 C2 C3 C4 D6 D7 S2 S3 S4",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of(p(1, "C5"), p(2, "CA"), p(3, "C6")));
    assertEquals(0, new PlayFacts(v).resources().controlLoss(p(4, "H2").action()));
  }

  @Test
  void differentRelativeTopRanksNeedOnlyTheCoverOfTheirUnspentUppers() {
    var h =
        List.of(row(1, Trump.HEART, p(0, "C2"), p(1, "SA"), p(2, "C3"), p(3, "C4"), p(4, "C5")));
    for (String[] shape :
        List.of(
            new String[] {"DK D2 S10 SJ SQ C10 CJ CQ H2", "D2", "4"},
            new String[] {"DK D2 D3 SJ SQ C10 CJ CQ H2", "D2", "0"})) {
      var v =
          view(
              4,
              0,
              Trump.HEART,
              16,
              shape[0],
              "",
              new CardFriend(card("SA")),
              new RevealedFriend(new Seat(1)),
              h,
              List.of(p(1, "S2"), p(2, "SK"), p(3, "S3")));
      var loss = new PlayFacts(v).resources().controlLoss(p(4, shape[1]).action());
      if (shape[2].equals("0")) assertEquals(0, loss);
      else assertTrue(loss > 0);
    }
  }

  @Test
  void traceAndReuseDoNotChangeTheDiscardResourceDecision() {
    var h =
        List.of(row(1, Trump.HEART, p(0, "D2"), p(1, "SA"), p(2, "D3"), p(3, "D4"), p(4, "D5")));
    var v =
        view(
            4,
            0,
            Trump.HEART,
            16,
            "H2 D6 D7 D8 D9 S2 S3 S4 S5",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of(
                new mighty.game.trick.PublicPlay(new Seat(1), new JokerLead(Suit.CLUB)),
                p(2, "C2"),
                p(3, "C4")));
    var traces = new ArrayList<TurnTrace>();
    var d = new RulePlayPolicy().recommend(v, traces::add);
    assertEquals(d.action(), new RulePlayPolicy().choose(v));
    assertEquals(d.action(), new RulePlayPolicy(false).choose(v));
    assertTrue(
        traces.stream()
            .flatMap(t -> t.revisions().stream())
            .anyMatch(
                r -> r.before().card().equals(card("H2")) && !r.after().card().equals(card("H2"))));
  }

  @Test
  void preservingCoverCannotAddThePointThatImmediatelyDefeatsTheContract() {
    var h =
        List.of(row(1, Trump.HEART, p(4, "C2"), p(0, "C3"), p(1, "SA"), p(2, "C4"), p(3, "C5")));
    var v =
        view(
            4,
            4,
            Trump.HEART,
            17,
            "DK D2 SJ SQ HJ HQ H2 H3 S2",
            "D7 D8 D9",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of(p(1, "C10"), p(2, "CJ"), p(3, "CA")));
    var f = new PlayFacts(v);
    assertFalse(ScoreSupport.lossWouldDefeatContract(v, f));
    assertTrue(ScoreSupport.lossWouldDefeatContract(v, f, 1));
    var d =
        f.resources()
            .preserveDiscardControls(
                new PlayDecision(p(4, "D2").action(), "수비 받침 제출 후보"), f.legalActions());
    assertEquals(0, d.action().card().points());
  }

  @Test
  void anEnemyJokerDoesNotMakeANecessarySideCoverTheCheapestDiscard() {
    for (var trump : List.of(Trump.DIAMOND, Trump.NO_TRUMP)) {
      var h =
          List.of(
              row(1, trump, p(0, "C2"), p(1, "SA"), p(2, "C3"), p(3, "C4"), p(4, "C5")),
              row(2, trump, p(1, "D2"), p(2, "D3"), p(3, "D4"), p(4, "D5"), p(0, "DA")));
      var v =
          view(
              4,
              0,
              trump,
              16,
              "HQ H2 H3 S10 SJ SQ C10 CJ",
              "",
              new CardFriend(card("SA")),
              new RevealedFriend(new Seat(1)),
              h,
              List.of(
                  new mighty.game.trick.PublicPlay(new Seat(0), new JokerLead(Suit.DIAMOND)),
                  p(1, "D6"),
                  p(2, "D7"),
                  p(3, "D8")));
      var d = new RulePlayPolicy().recommend(v);
      assertFalse(Set.of(card("H2"), card("H3")).contains(d.action().card()), d.reason());
    }
  }
}
