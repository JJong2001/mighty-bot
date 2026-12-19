package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.action.*;
import mighty.game.friend.*;
import mighty.game.trick.PublicPlay;
import mighty.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DeclarerJokerInitiativeTest {

  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test
  void keepsOpeningLeadToUseExternalJokerCall() {
    var v =
        view(
            0,
            0,
            Trump.HEART,
            16,
            "CA C3 C6 D2 D4 DQ H2 H4 H7 HK",
            "S2 S3 D5",
            new CardFriend(card("SA")),
            UnrevealedFriend.INSTANCE,
            List.of(),
            List.of());
    assertEquals(card("CA"), policy.choose(v).card());
    var opening = row(1, Trump.HEART, p(0, "CA"), p(1, "C2"), p(2, "C4"), p(3, "C5"), p(4, "C7"));
    var next = view(0, 0, Trump.HEART, 16, "C3 C6 D2 D4 DQ H2 H4 H7 HK", "S2 S3 D5",
        new CardFriend(card("SA")), UnrevealedFriend.INSTANCE, List.of(opening), List.of());
    assertEquals(new StandardPlay((StandardCard) card("C3"), true), policy.choose(next));
  }

  @ParameterizedTest
  @CsvSource({"HA,C3", "HK,HA"})
  void doesNotSpendOnlyControlForOnePointOnLastSeat(String top, String spent) {
    var h =
        List.of(row(1, Trump.HEART, p(0, "C2"), p(1, "SA"), p(2, spent), p(3, "C4"), p(4, "C5")));
    var v =
        view(
            0,
            0,
            Trump.HEART,
            16,
            "H2 H4 H6 " + top + " D3 D5 DK S2 S3",
            "C6 C7 C8",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of(p(1, "H8"), p(2, "HQ"), p(3, "H5"), p(4, "H7")));
    assertEquals(0, policy.choose(v).card().points());
  }

  @Test
  void usesAvailableRuffRatherThanJokerForPoints() {
    var h =
        List.of(row(1, Trump.HEART, p(0, "CA"), p(1, "SA"), p(2, "C2"), p(3, "C3"), p(4, "C4")));
    var v =
        view(
            0,
            0,
            Trump.HEART,
            16,
            "H2 H4 H6 HK JK S2 S3 C5 C6",
            "C7 C8 C9",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of(p(1, "D2"), p(2, "DA"), p(3, "DK"), p(4, "DQ")));
    assertTrue(policy.choose(v).card() instanceof StandardCard c && c.suit() == Suit.HEART);
  }

  @Test
  void takesClubReturnWithPromotedKing() {
    var nt = Trump.NO_TRUMP;
    var v = view(0, 0, nt, 15, "S8 SQ SA CK C10 H8 JK", "H2 H3 H4",
        new CardFriend(card("CA")), new RevealedFriend(new Seat(4)),
        List.of(
            row(1, nt, p(0, "DA"), p(1, "D3"), p(2, "D4"), p(3, "D5"), p(4, "D6")),
            row(2, nt, p(0, "C2"), p(1, "C3"), p(2, "C4"), p(3, "C5"), p(4, "CJ")),
            row(3, nt, p(4, "CA"), p(0, "C6"), p(1, "C7"), p(2, "C8"), p(3, "CQ"))),
        List.of(p(4, "C9")));
    var result = policy.recommend(v);
    assertEquals(card("CK"), result.action().card(), result::reason);
  }

  @Test
  void usesJokerWhenOrdinaryCardCannotBeatTheLead() {
    var nt = Trump.NO_TRUMP;
    var v = view(0, 0, nt, 17, "CK C10 H8 JK S8 SQ D2 D4 D6", "H2 H3 H4",
        SpecialFriend.FIRST_TRICK, new RevealedFriend(new Seat(1)),
        List.of(row(1, nt, p(0, "S5"), p(1, "SK"), p(2, "S3"), p(3, "S4"), p(4, "S2"))),
        List.of(p(1, "C4"), p(2, "CA"), p(3, "CQ"), p(4, "CJ")));
    assertEquals(card("JK"), policy.choose(v).card());
  }

  @Test
  void clearsTrumpWithAceKeepingJokerForSpades() {
    var v = view(0, 0, Trump.DIAMOND, 17, "S8 SA D4 D5 D7 D8 D9 DA JK", "D2 D3 D6",
        SpecialFriend.FIRST_TRICK, new RevealedFriend(new Seat(1)),
        List.of(row(1, Trump.DIAMOND, p(0, "S5"), p(1, "SK"), p(2, "S2"), p(3, "S3"), p(4, "S4"))),
        List.of(p(1, "D10"), p(2, "DJ"), p(3, "DQ"), p(4, "DK")));
    var result = policy.recommend(v);
    assertEquals(card("DA"), result.action().card(), result::reason);
    var sweep = row(2, Trump.DIAMOND, p(1, "D10"), p(2, "DJ"), p(3, "DQ"), p(4, "DK"),
        new PublicPlay(new Seat(0), result.action()));
    assertEquals(new Seat(0), sweep.winner());
    var next = view(0, 0, Trump.DIAMOND, 17, "S8 SA D4 D5 D7 D8 D9 JK", "D2 D3 D6",
        SpecialFriend.FIRST_TRICK, new RevealedFriend(new Seat(1)),
        List.of(v.context().history().get(0), sweep), List.of());
    assertTrue(new TrumpControl(next, new PlayFacts(next)).outside().isEmpty());
    var lead = policy.choose(next);
    assertTrue(lead.equals(new JokerLead(Suit.SPADE)) || lead.equals(p(0, "SA").action()));
    var draw = row(3, Trump.DIAMOND, new PublicPlay(new Seat(0), lead),
        p(1, "S6"), p(2, "S7"), p(3, "S9"), p(4, "S10"));
    assertEquals(new Seat(0), draw.winner());
    var rest = lead instanceof JokerLead ? "SA" : "JK";
    var afterDraw = view(0, 0, Trump.DIAMOND, 17, "S8 D4 D5 D7 D8 D9 " + rest, "D2 D3 D6",
        SpecialFriend.FIRST_TRICK, new RevealedFriend(new Seat(1)),
        List.of(v.context().history().get(0), sweep, draw), List.of());
    var finish = policy.choose(afterDraw);
    assertEquals(lead instanceof JokerLead ? p(0, "SA").action() : new JokerLead(Suit.SPADE), finish);
    // Only this split removes both outstanding honors in one more round.
    var split = row(4, Trump.DIAMOND, new PublicPlay(new Seat(0), finish),
        p(1, "SJ"), p(2, "SQ"), p(3, "H2"), p(4, "H3"));
    assertEquals(new Seat(0), split.winner());
    var promoted = view(0, 0, Trump.DIAMOND, 17, "S8 D4 D5 D7 D8 D9", "D2 D3 D6",
        SpecialFriend.FIRST_TRICK, new RevealedFriend(new Seat(1)),
        List.of(v.context().history().get(0), sweep, draw, split), List.of());
    assertTrue(new PlayFacts(promoted).isSuitTop(card("S8")));
  }
}
