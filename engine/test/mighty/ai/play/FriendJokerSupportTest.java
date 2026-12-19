package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.action.*;
import mighty.game.bidding.Bid;
import mighty.game.friend.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FriendJokerSupportTest {

  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test
  void friendDoesNotSweepAfterRequestedTrumpBlockerWasRemoved() {
    var h =
        List.of(
            row(1, Trump.HEART, p(0, "CA"), p(1, "C2"), p(2, "C3"), p(3, "C4"), p(4, "C5")),
            row(2, Trump.HEART, p(0, "HK"), p(1, "HA"), p(2, "SA"), p(3, "H4"), p(4, "H5")));
    var v =
        view(
            2,
            0,
            Trump.HEART,
            16,
            "JK H2 H3 D2 D3 D4 S2 S3",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(2)),
            h,
            List.of());
    assertFalse(policy.choose(v) instanceof JokerLead j && j.declaredSuit() == Suit.HEART);
  }

  @Test
  void friendKeepsPromotedSideTopOnDeclarerJoker() {
    var h =
        List.of(
            row(1, Trump.HEART, p(0, "CA"), p(1, "SA"), p(2, "C2"), p(3, "C3"), p(4, "C4")),
            row(2, Trump.HEART, p(1, "C5"), p(2, "C6"), p(3, "C7"), p(4, "C8"), p(0, "C10")));
    var v =
        view(
            1,
            0,
            Trump.HEART,
            16,
            "C9 CK H2 H3 H4 S2 S3 S4",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of(new mighty.game.trick.PublicPlay(new Seat(0), new JokerLead(Suit.DIAMOND))));
    assertNotEquals(card("CK"), policy.choose(v).card());
  }

  @Test
  void loneTrumpAfterOpponentTopRuffDoesNotJustifyExchange() {
    var contract = new mighty.game.bidding.Bid(16, Trump.SPADE);
    var history = List.of(
        row(1, Trump.SPADE, p(0, "DA"), p(1, "D3"), p(2, "D4"), p(3, "D5"), p(4, "D6")),
        row(2, Trump.SPADE, p(0, "SK"), p(1, "S2"), p(2, "H5"), p(3, "S7"), p(4, "S8")),
        row(3, Trump.SPADE, p(0, "SQ"), p(1, "S3"), p(2, "H6"), p(3, "H10"), p(4, "S9")),
        row(4, Trump.SPADE, p(0, "SJ"), p(1, "S4"), p(2, "H7"), p(3, "HJ"), p(4, "HK")),
        row(5, Trump.SPADE, p(0, "S10"), p(1, "S6"), p(2, "H8"), p(3, "HQ"), p(4, "HA")),
        row(6, Trump.SPADE, p(0, "CA"), p(1, "SA"), p(2, "C3"), p(3, "C4"), p(4, "C5")));
    var v = replay(contract, contract, new CardFriend(Joker.INSTANCE),
        List.of("DA SK SQ SJ S10 S5 CA C2 DK H2",
            "SA S2 S3 S4 S6 D3 D2 H9 H3 H4",
            "JK D4 H5 H6 H7 H8 C3 CK D8 D9",
            "S7 D5 C4 H10 HJ HQ D7 C6 C7 C8",
            "S8 S9 D6 C5 HK HA C9 C10 CJ CQ"), "D10 DJ DQ", history, List.of(p(1, "D2")));
    var facts = new PlayFacts(v);
    assertEquals(new Seat(1), history.get(5).winner());
    assertEquals(List.of(card("S5")), facts.cards().trumps().outside());
    assertFalse(new TrumpControl(v, facts).needsSpecialSweep(),
        "Opponent's spent ace does not justify spending Joker to draw a lone low trump");
  }
}
