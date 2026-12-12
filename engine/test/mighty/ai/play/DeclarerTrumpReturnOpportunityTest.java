package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.*;
import mighty.game.friend.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class DeclarerTrumpReturnOpportunityTest {
  @Test
  void declarerCanUseJokerOnADevelopmentReturnWithMightyFriendAlreadyActed() {
    var h =
        List.of(
            row(1, Trump.CLUB, p(0, "HA"), p(1, "H2"), p(2, "H3"), p(3, "H4"), p(4, "H5")),
            row(2, Trump.CLUB, p(0, "C2"), p(1, "C7"), p(2, "CJ"), p(3, "D2"), p(4, "CK")));
    var v =
        view(
            0,
            0,
            Trump.CLUB,
            16,
            "D8 DQ DK C3 C6 C8 C9 JK",
            "S2 S3 S4",
            new CardFriend(card("SA")),
            UnrevealedFriend.INSTANCE,
            h,
            List.of(p(4, "C5")));
    var trace = new ArrayList<TurnTrace>();
    var d = new RulePlayPolicy().recommend(v, trace::add);
    assertEquals(Joker.INSTANCE, d.action().card(), d.reason());
  }

  @Test
  void ordinaryTrumpControlAvoidsUnneededJokerRecovery() {
    var h = returnHistory();
    var v =
        view(
            0,
            0,
            Trump.CLUB,
            16,
            "DQ DK C3 C6 C8 C9 CA JK",
            "S2 S3 S4",
            new CardFriend(card("SA")),
            UnrevealedFriend.INSTANCE,
            h,
            List.of(p(4, "C5")));
    var d = new RulePlayPolicy().recommend(v);
    assertNotEquals(Joker.INSTANCE, d.action().card(), d.reason());
  }

  @Test
  void recoveredTrumpLeadContinuesTowardMightySupport() {
    var h = new ArrayList<>(returnHistory());
    h.add(row(3, Trump.CLUB, p(4, "C5"), p(0, "JK"), p(1, "CT"), p(2, "CQ"), p(3, "D3")));
    var v =
        view(
            0,
            0,
            Trump.CLUB,
            16,
            "D8 DQ DK C3 C6 C8 C9",
            "S2 S3 S4",
            new CardFriend(card("SA")),
            UnrevealedFriend.INSTANCE,
            h,
            List.of());
    var d = new RulePlayPolicy().recommend(v);
    assertTrue(d.action().card() instanceof StandardCard c && c.suit() == Suit.CLUB, d.reason());
  }

  @Test
  void designatedMightyChangesTeamSafetyWithoutFixingItsOwner() {
    var v =
        view(
            0,
            0,
            Trump.CLUB,
            16,
            "D8 DQ DK C3 C6 C8 C9 JK",
            "S2 S3 S4",
            new CardFriend(card("SA")),
            UnrevealedFriend.INSTANCE,
            returnHistory(),
            List.of(p(4, "C5")));
    var f = new PlayFacts(v);
    var j =
        f.winningActions().stream()
            .filter(a -> a.card() instanceof Joker)
            .findFirst()
            .orElseThrow();
    assertTrue(f.locations().possibleHolders(card("SA")).size() > 1);
    assertFalse(f.isSecured(new mighty.game.trick.PublicPlay(v.self(), j)));
    assertEquals(BoardInference.LeadProspect.OWN_SIDE, f.board().planAfter(v, j).leadProspect());
  }

  private static List<mighty.game.trick.PublicTrick> returnHistory() {
    return List.of(
        row(1, Trump.CLUB, p(0, "HA"), p(1, "H2"), p(2, "H3"), p(3, "H4"), p(4, "H5")),
        row(2, Trump.CLUB, p(0, "C2"), p(1, "C7"), p(2, "CJ"), p(3, "D2"), p(4, "CK")));
  }

  @Test
  void sameTrumpReturnDevelopmentWorksOutsideClubs() {
    var h =
        List.of(
            row(1, Trump.HEART, p(0, "CA"), p(1, "C2"), p(2, "C3"), p(3, "C4"), p(4, "C5")),
            row(2, Trump.HEART, p(0, "H2"), p(1, "H7"), p(2, "HJ"), p(3, "D2"), p(4, "HK")));
    var v =
        view(
            0,
            0,
            Trump.HEART,
            16,
            "D8 DQ DK H3 H6 H8 H9 JK",
            "S2 S3 S4",
            new CardFriend(card("SA")),
            UnrevealedFriend.INSTANCE,
            h,
            List.of(p(4, "H5")));
    var d = new RulePlayPolicy().recommend(v);
    assertEquals(Joker.INSTANCE, d.action().card(), d.reason());
  }
  @Test
  void keepsQueenUnderFriendsAceForJokerToDrawTheMissingKing() {
    var history =
        List.of(
            row(1, Trump.HEART, p(0, "D3"), p(1, "SA"), p(2, "D2"), p(3, "D4"), p(4, "D5")));
    var v =
        view(
            0, 0, Trump.HEART, 16, "H3 H6 H8 HQ C8 C9 DK S7 JK", "S2 S3 S4",
            new CardFriend(card("SA")), new RevealedFriend(new Seat(1)), history,
            List.of(p(1, "HA"), p(2, "H2"), p(3, "H4"), p(4, "H5")));
    var choice = new RulePlayPolicy().recommend(v);
    assertEquals(card("H3"), choice.action().card(), choice.reason());
  }

  @Test
  void keepsQueenWhenFriendsTrumpJokerCanDrawTheMissingKingBehindIt() {
    var history =
        List.of(
            row(1, Trump.HEART, p(0, "D3"), p(1, "D2"), p(2, "D4"), p(3, "D5"), p(4, "SA")),
            row(2, Trump.HEART, p(4, "HA"), p(0, "H3"), p(1, "H2"), p(2, "H4"), p(3, "H5")));
    var v =
        view(
            0, 0, Trump.HEART, 16, "H6 H8 HQ C8 C9 DK S7 S8", "S2 S3 S4",
            new CardFriend(card("SA")), new RevealedFriend(new Seat(4)), history,
            List.of(new mighty.game.trick.PublicPlay(new Seat(4), new mighty.game.action.JokerLead(Suit.HEART))));
    var choice = new RulePlayPolicy().recommend(v);
    assertEquals(card("H6"), choice.action().card(), choice.reason());
  }
}
