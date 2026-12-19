package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.action.*;
import mighty.game.friend.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class OppositionJokerPressureFeedbackTest {

  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test
  void oppositionJokerPromotesRemainingTrump() {
    String own = "SQ JK D2";
    var trick = List.of(p(0, "SK"));
    var h =
        List.of(
            row(1, Trump.SPADE, p(0, "DA"), p(1, "D3"), p(2, "D4"), p(3, "D5"), p(4, "D6")),
            row(2, Trump.SPADE, p(0, "CA"), p(1, "C2"), p(2, "C3"), p(3, "C4"), p(4, "C5")),
            row(3, Trump.SPADE, p(0, "CK"), p(1, "C6"), p(2, "C7"), p(3, "C8"), p(4, "C9")),
            row(4, Trump.SPADE, p(0, "HA"), p(1, "H2"), p(2, "H3"), p(3, "H4"), p(4, "H5")),
            row(5, Trump.SPADE, p(0, "HK"), p(1, "H6"), p(2, "H7"), p(3, "H8"), p(4, "H9")),
            row(6, Trump.SPADE, p(0, "SA"), p(1, "SJ"), p(2, "S10"), p(3, "D7"), p(4, "D8")),
            row(7, Trump.SPADE, p(0, "HQ"), p(1, "H10"), p(2, "HJ"), p(3, "D9"), p(4, "D10")));
    var v = view(1, 0, Trump.SPADE, 16, own, "", SpecialFriend.NONE, NoFriend.INSTANCE, h, trick);
    assertEquals(Joker.INSTANCE, policy.choose(v).card());
  }

  @Test
  void oppositionPressuresWithConnectedTopBeforeLastDeclarer() {
    var h =
        List.of(row(1, Trump.HEART, p(0, "CA"), p(1, "SA"), p(2, "C2"), p(3, "C3"), p(4, "C4")));
    var v =
        view(
            3,
            0,
            Trump.HEART,
            16,
            "HA HK H2 D2 D3 D4 S2 S3 S4",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of(p(1, "H7"), p(2, "HJ")));
    assertTrue(
        List.of(card("HK"), card("HA")).contains(policy.choose(v).card()),
        policy.recommend(v).reason());
  }
}
