package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.friend.*;
import mighty.model.Joker;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

/** Confirms two public tapes from the red-suite audit have actual legal completions. */
class BlindPlayTapeVerificationTest {
  @Test
  void heartVoidPressureTapeFromArchivedRow64() {
    var trump = Trump.NO_TRUMP;
    var bid = new Bid(17, trump);
    var history = List.of(
        row(1, trump, p(0,"C2"), p(1,"CA"), p(2,"C3"), p(3,"C4"), p(4,"C5")),
        row(2, trump, p(1,"H9"), p(2,"H2"), p(3,"H3"), p(4,"H4"), p(0,"D2")));
    var v = replay(bid, bid, new CardFriend(Joker.INSTANCE), List.of("C2 D2 SA SK SQ SJ S10 DA DK DQ",
            "CA H9 H5 H6 H7 H8 H10 HJ HQ HK",
            "C3 H2 JK HA S2 S3 S4 S5 S6 S7",
            "C4 H3 S8 S9 D3 D4 D5 D6 D7 D8",
            "C5 H4 D9 D10 DJ C6 C10 CJ CQ CK"),
        "C7 C8 C9", history);
    assertEquals(new Seat(1), v.self());
    assertEquals(UnrevealedFriend.INSTANCE, v.context().friendStatus());
    assertTrue(new PlayFacts(v).cards().isVoid(new Seat(0), mighty.model.Suit.HEART));
    assertEquals(1, history.stream().mapToInt(mighty.game.trick.PublicTrick::points).sum());
  }

  @Test
  void heartDevelopmentBeforeJokerCallTapeFromArchivedRow67() {
    var trump = Trump.NO_TRUMP;
    var bid = new Bid(15, trump);
    var history = List.of(
        row(1, trump, p(0,"D2"), p(1,"DA"), p(2,"D6"), p(3,"D4"), p(4,"DJ")),
        row(2, trump, p(1,"D3"), p(2,"D7"), p(3,"D5"), p(4,"H10"), p(0,"DK")),
        row(3, trump, p(0,"SA"), p(1,"SJ"), p(2,"S7"), p(3,"S2"), p(4,"S3")),
        row(4, trump, p(0,"HA"), p(1,"H8"), p(2,"H9"), p(3,"H7"), p(4,"H5")));
    var v = replay(bid, bid, new CardFriend(card("DA")), List.of("D2 DK SA HA JK HJ H3 H2 C6 C5",
            "DA D3 SJ H8 D8 D9 D10 DQ S4 S8",
            "D6 D7 S7 H9 S9 S10 SQ SK H4 H6",
            "D4 D5 S2 H7 HQ HK CA C2 C3 C4",
            "DJ H10 S3 H5 C7 C8 C9 CJ CQ CK"),
        "S6 C10 S5", history);
    assertEquals(new Seat(0), v.self());
    assertEquals(new RevealedFriend(new Seat(1)), v.context().friendStatus());
    assertEquals(7, history.stream().mapToInt(mighty.game.trick.PublicTrick::points).sum());
  }
}
