package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.*;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class JokerResourceDecisionTest {
  @Test
  void queenWithTwoCoversCanBeEstablishedOnMightyBeforeGun() {
    var v = onMighty("HQ H2 H3 JK D2 D3 D4 S2 S3", false);
    var f = new PlayFacts(v);
    var res = new CardResources(v, f);
    var saved = res.after(p(1, "JK").action(), Suit.HEART);
    var spent = res.after(p(1, "H2").action(), Suit.HEART);
    assertEquals(2, saved.maximumRounds());
    assertTrue(saved.survivesWorst());
    assertFalse(spent.survivesWorst());
    assertEquals(Joker.INSTANCE, new RulePlayPolicy().choose(v).card());
  }

  @Test
  void kingWithTwoCoversAlreadySurvivesAndDoesNotNeedJokerOnMighty() {
    var v = onMighty("HK H2 H3 JK D2 D3 D4 S2 S3", false);
    var f = new PlayFacts(v);
    assertTrue(new CardResources(v, f).after(p(1, "H2").action(), Suit.HEART).survivesWorst());
    assertNotEquals(Joker.INSTANCE, new RulePlayPolicy().choose(v).card());
  }

  @Test
  void queenWithOneCoverIsNotEstablishedByDiscardingJokerOnMighty() {
    var v = onMighty("HQ H2 JK D2 D3 D4 S2 S3 C2", false);
    var f = new PlayFacts(v);
    assertFalse(new CardResources(v, f).after(p(1, "JK").action(), Suit.HEART).survivesWorst());
    assertNotEquals(Joker.INSTANCE, new RulePlayPolicy().choose(v).card());
  }

  @Test
  void safeJokerCapturePathCanReplaceOneFutureRound() {
    var v = onMighty("HQ H2 H3 JK D2 D3 D4 S2 C3", false);
    var f = new PlayFacts(v);
    assertTrue(
        new CardResources(v, f).after(p(1, "H2").action(), Suit.HEART).captureCanReplaceRound());
    assertNotEquals(Joker.INSTANCE, new RulePlayPolicy().choose(v).card());
  }

  @Test
  void keepsRuffReserveAlongsidePointTrumpsEvenWhenTheTopAlreadySurvives() {
    var trump = Trump.CLUB;
    var v =
        view(
            2,
            4,
            trump,
            16,
            "S5 C9 DK C8 CJ CA JK S9 S4",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(0)),
            List.of(row(1, trump, p(4, "HA"), p(0, "H7"), p(1, "HJ"), p(2, "H10"), p(3, "H4"))),
            List.of(p(4, "C4"), p(0, "SA"), p(1, "C2")));
    var f = new PlayFacts(v);
    var resources = new CardResources(v, f);
    assertTrue(resources.after(p(2, "C8").action(), Suit.CLUB).survivesWorst());
    assertEquals(Joker.INSTANCE, new RulePlayPolicy().choose(v).card());
  }

  @Test
  void preservesJokerWhenTheOnlyLowTrumpWouldJustCoverOneScoringTrump() {
    var trump = Trump.SPADE;
    var v =
        view(
            2,
            4,
            trump,
            16,
            "JK H3 CK H2 S3 SK H9 D2 D10",
            "",
            new CardFriend(card("DA")),
            new RevealedFriend(new Seat(1)),
            List.of(row(1, trump, p(4, "CA"), p(0, "C9"), p(1, "C6"), p(2, "C4"), p(3, "C2"))),
            List.of(p(4, "S6"), p(0, "SQ"), p(1, "DA")));
    var f = new PlayFacts(v);
    var resources = new CardResources(v, f);
    assertTrue(resources.after(p(2, "JK").action(), Suit.SPADE).survivesWorst());
    assertFalse(resources.after(p(2, "S3").action(), Suit.SPADE).survivesWorst());
    assertEquals(card("S3"), new RulePlayPolicy().choose(v).card());
  }

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.CsvSource({
    "HA JK D2 D3 D4 S2 S3 C2 C4,false",
    "HA HK JK D2 D3 D4 S2 S3 C2,false",
    "HA HQ JK D2 D3 D4 S2 S3 C2,true"
  })
  void pointsAreProtectedUsingCurrentRankRatherThanAceKingNames(String own, boolean kingSpent) {
    var v = onMighty(own, kingSpent);
    assertEquals(Joker.INSTANCE, new RulePlayPolicy().choose(v).card());
  }

  @Test
  void waterLetsBothJokerAndPointTopRemain() {
    var v = onMighty("HA H2 JK D2 D3 D4 S2 S3 C2", false);
    assertEquals(card("H2"), new RulePlayPolicy().choose(v).card());
  }

  @Test
  void afterMightyJokerCanCatchAnUpperAndKeepCoverForTheOther() {
    var h =
        List.of(row(1, Trump.HEART, p(0, "D8"), p(1, "D5"), p(2, "D6"), p(3, "SA"), p(4, "D7")));
    var v =
        view(
            1,
            0,
            Trump.HEART,
            16,
            "HQ H2 JK D2 D3 D4 S2 S3 C2",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(3)),
            h,
            List.of(p(3, "HA"), p(4, "H8"), p(0, "H9")));
    var f = new PlayFacts(v);
    assertEquals(1, new CardResources(v, f).after(p(1, "JK").action(), Suit.HEART).maximumRounds());
    assertEquals(card("H2"), new RulePlayPolicy().choose(v).card());
    var next = view(
        1, 0, Trump.HEART, 16, "HQ JK D2 D3 D4 S2 S3 C2", "",
        new CardFriend(card("SA")), new RevealedFriend(new Seat(3)),
        List.of(h.get(0), row(2, Trump.HEART, p(3, "HA"), p(4, "H8"), p(0, "H9"),
            p(1, "H2"), p(2, "H3"))),
        List.of(p(3, "H4"), p(4, "H5"), p(0, "HK")));
    assertEquals(Joker.INSTANCE, new RulePlayPolicy().choose(next).card());
    assertTrue(new PlayFacts(next).isSuitTop(card("HQ")));
  }

  @Test
  void concentratedHigherCardsNeedSeparateRoundsButUncertainDistributionHasABetterCase() {
    var h =
        List.of(row(1, Trump.HEART, p(0, "CA"), p(1, "C5"), p(2, "C8"), p(3, "C9"), p(4, "C10")),
            row(2, Trump.HEART, p(0, "H2"), p(1, "C2"), p(2, "H3"), p(3, "C3"), p(4, "C4")));
    var v =
        view(
            0,
            0,
            Trump.HEART,
            16,
            "HQ H4 H5 JK S2 S3 C6 D6",
            "H6 S7 S8",
            new CardFriend(card("C2")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of(p(2, "D2"), p(3, "D3"), p(4, "D4")));
    var f = new PlayFacts(v);
    var concentrated = new CardResources(v, f).after(p(0, "JK").action(), Suit.HEART);
    assertEquals(Set.of(new Seat(2)), f.locations().possibleHolders(card("HA")));
    assertEquals(2, concentrated.minimumRounds());
    assertEquals(2, concentrated.maximumRounds());
    var uncertain = onMighty("HQ H2 H3 JK D2 D3 D4 S2 S3", false);
    var uf = new PlayFacts(uncertain);
    var spread = new CardResources(uncertain, uf).after(p(1, "JK").action(), Suit.HEART);
    assertTrue(spread.minimumRounds() < spread.maximumRounds());
  }

  @Test
  void sameHandChangesJokerUseWhenOnlyPublicGunExposureChanges() {
    var exposed = onMighty("HQ H2 H3 JK D2 D3 D4 S2 S3", false);
    var h =
        List.of(row(1, Trump.HEART, p(0, "DA"), p(1, "D5"), p(2, "H7"), p(3, "C3"), p(4, "D8")));
    var safe =
        view(
            1,
            0,
            Trump.HEART,
            16,
            "HQ H2 H3 JK D2 D3 D4 S2 S3",
            "",
            exposed.friendSelection(),
            exposed.context().friendStatus(),
            h,
            exposed.trick());
    assertEquals(Joker.INSTANCE, new RulePlayPolicy().choose(exposed).card());
    assertNotEquals(Joker.INSTANCE, new RulePlayPolicy().choose(safe).card());
  }

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.EnumSource(
      value = Role.class,
      names = {"DECLARER", "FRIEND"})
  void independentPointControlProtectionAlsoAppliesToGovernmentRoles(Role role) {
    var own = "HA JK D2 D3 D4 S2 S3 C2 C4";
    View v;
    if (role == Role.FRIEND) {
      var source = onMighty(own, false);
      v =
          view(
              1,
              0,
              Trump.HEART,
              16,
              own,
              "",
              new CardFriend(card("D5")),
              new RevealedFriend(new Seat(1)),
              source.context().history(),
              source.trick());
    } else {
      var h =
          List.of(row(1, Trump.HEART, p(1, "DA"), p(2, "H7"), p(3, "D7"), p(4, "D8"), p(0, "D5")));
      v =
          view(
              1,
              1,
              Trump.HEART,
              16,
              own,
              "C6 C7 C8",
              new CardFriend(card("D8")),
              new RevealedFriend(new Seat(4)),
              h,
              List.of(p(2, "H4"), p(3, "SA"), p(4, "H5"), p(0, "H6")));
    }
    assertEquals(role, v.role());
    assertEquals(Joker.INSTANCE, new RulePlayPolicy().choose(v).card());
  }

  private static View onMighty(String own, boolean kingSpent) {
    var h =
        List.of(
            row(
                1,
                Trump.HEART,
                p(0, "DA"),
                p(1, "D5"),
                p(2, kingSpent ? "HK" : "H7"),
                p(3, "D7"),
                p(4, "D8")));
    return view(
        1,
        0,
        Trump.HEART,
        16,
        own,
        "",
        new CardFriend(card("D8")),
        new RevealedFriend(new Seat(4)),
        h,
        List.of(p(2, "H4"), p(3, "SA"), p(4, "H5"), p(0, "H6")));
  }
}
