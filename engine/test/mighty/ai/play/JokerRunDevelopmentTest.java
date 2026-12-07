package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.friend.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class JokerRunDevelopmentTest {
  @Test
  void declarerTestsRemainingOrdinaryTopsBeforeCallingJokerInTheSameSuit() {
    var h =
        List.of(row(1, Trump.NO_TRUMP, p(0, "CQ"), p(1, "C5"), p(2, "C6"), p(3, "C7"), p(4, "C8")));
    var v =
        view(
            0,
            0,
            Trump.NO_TRUMP,
            17,
            "C2 C3 C4 CK CA SA D2 H2 S2",
            "H7 H8 H9",
            new CardFriend(Joker.INSTANCE),
            UnrevealedFriend.INSTANCE,
            h,
            List.of());
    var traces = new ArrayList<TurnTrace>();
    var d = new RulePlayPolicy().recommend(v, traces::add);
    assertEquals(d.action(), new RulePlayPolicy().recommend(v).action());
    assertEquals(d.action(), traces.get(0).selected());
    assertTrue(Set.of(card("CK"), card("CA")).contains(d.action().card()), d.reason());
  }

  @Test
  void remainingBlockersStillRequestJokerInTheDevelopingSuit() {
    var h =
        List.of(
            row(1, Trump.NO_TRUMP, p(0, "CQ"), p(1, "C5"), p(2, "C6"), p(3, "H3"), p(4, "S3")),
            row(2, Trump.NO_TRUMP, p(0, "CA"), p(1, "C7"), p(2, "C8"), p(3, "H4"), p(4, "S4")),
            row(3, Trump.NO_TRUMP, p(0, "CK"), p(1, "C9"), p(2, "D3"), p(3, "H5"), p(4, "S5")));
    var v =
        view(
            0,
            0,
            Trump.NO_TRUMP,
            17,
            "C2 C3 C4 SA D2 H2 S2",
            "H7 H8 H9",
            new CardFriend(Joker.INSTANCE),
            UnrevealedFriend.INSTANCE,
            h,
            List.of());
    var d = new RulePlayPolicy().recommend(v);
    assertTrue(d.action().card() instanceof StandardCard c && c.suit() == Suit.CLUB, d.reason());
    assertFalse(new PlayFacts(v).isSuitTop(d.action().card()));
  }

  @Test
  void clearedMainRunsLowWinnersWithoutCallingJoker() {
    var h =
        List.of(
            row(1, Trump.NO_TRUMP, p(0, "CQ"), p(1, "C5"), p(2, "C6"), p(3, "C7"), p(4, "C8")),
            row(2, Trump.NO_TRUMP, p(0, "CA"), p(1, "C9"), p(2, "CT"), p(3, "CJ"), p(4, "D3")),
            row(3, Trump.NO_TRUMP, p(0, "CK"), p(1, "H3"), p(2, "D4"), p(3, "S3"), p(4, "D5")));
    var v =
        view(
            0,
            0,
            Trump.NO_TRUMP,
            17,
            "C2 C3 C4 SA D2 H2 S2",
            "H7 H8 H9",
            new CardFriend(Joker.INSTANCE),
            UnrevealedFriend.INSTANCE,
            h,
            List.of());
    var d = new RulePlayPolicy().recommend(v);
    assertTrue(d.action().card() instanceof StandardCard c && c.suit() == Suit.CLUB, d.reason());
    assertTrue(new PlayFacts(v).isSuitTop(d.action().card()));
  }

  @Test
  void sameDevelopmentOrderWorksInHeartsWithDifferentConnectedRanks() {
    var h =
        List.of(row(1, Trump.NO_TRUMP, p(0, "HA"), p(1, "H5"), p(2, "H6"), p(3, "H7"), p(4, "H8")));
    var v =
        view(
            0,
            0,
            Trump.NO_TRUMP,
            17,
            "H2 H3 H4 HJ HQ SA D2 C2 S2",
            "H9 HT HK",
            new CardFriend(Joker.INSTANCE),
            UnrevealedFriend.INSTANCE,
            h,
            List.of());
    var d = new RulePlayPolicy().recommend(v);
    assertTrue(Set.of(card("HJ"), card("HQ")).contains(d.action().card()), d.reason());
  }
}
