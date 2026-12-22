package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import mighty.game.Seat;
import mighty.game.friend.CardFriend;
import mighty.game.friend.NoFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.View;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class ColleaguePlayFeedbackTest {

  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test
  void looksForJokerFriendInSideSuitWithFiveTrumpsHeadedByAceKingQueen() {
    var trump = Trump.HEART;
    var view =
        view(
            0, 0, trump, 16, "HA HK HQ H7 H8 C2 C3 D2 D3", "C4 D4 S2",
            new CardFriend(Joker.INSTANCE), UnrevealedFriend.INSTANCE,
            List.of(row(1, trump, p(0, "SA"), p(1, "S3"), p(2, "S4"), p(3, "S5"), p(4, "S6"))),
            List.of());
    var selected = policy.choose(view);
    assertFalse(trump.matches(((StandardCard) selected.card()).suit()));
  }

  @Test
  void takesFriendsSideReturnWithKingWhenTheOppositionHasNoTrumpLeft() {
    assertEquals(card("HK"), policy.choose(heartReturn(false)).card());
  }

  @Test
  void keepsTheUsualCheapWinnerWhenTheOppositionStillHasTrump() {
    assertEquals(card("HJ"), policy.choose(heartReturn(true)).card());
  }

  @Test
  void savesJokerWhenMightyCanCoverItBehind() {
    assertEquals(card("D3"), policy.choose(diamondTen(false)).card());
  }

  @Test
  void stillUsesJokerForThePointTrumpWhenMightyHasBeenPlayed() {
    assertEquals(Joker.INSTANCE, policy.choose(diamondTen(true)).card());
  }

  private static View heartReturn(boolean hasTrump) {
    var trump = Trump.DIAMOND;
    return view(
        2, 0, trump, 16, hasTrump ? "HA HK HJ D9 C6 C7" : "HA HK HJ C2 C6 C7", "",
        new CardFriend(Joker.INSTANCE), new RevealedFriend(new Seat(1)),
        List.of(
            row(1, trump, p(0, "SA"), p(1, "D6"), p(2, "C3"), p(3, "S5"), p(4, "S6")),
            row(2, trump, p(0, "DK"), p(1, "DQ"), p(2, "DJ"), p(3, "S3"), p(4, "S4")),
            row(3, trump, p(0, "DA"), p(1, "D10"), p(2, hasTrump ? "D7" : "C8"),
                p(3, "C9"), p(4, "C10")),
            row(4, trump, p(0, "H3"), p(1, "JK"), p(2, "H2"), p(3, "H4"), p(4, "H5"))),
        List.of(p(1, "H6")));
  }

  private static View diamondTen(boolean mightyPlayed) {
    var trump = Trump.DIAMOND;
    var first =
        row(1, trump, p(0, mightyPlayed ? "SA" : "HA"), p(1, "H2"), p(2, "S3"),
            p(3, "H4"), p(4, "H5"));
    return view(
        2, 0, trump, 16, "S4 D3 D5 D8 C3 CJ CK CA JK", "",
            mightyPlayed ? mighty.game.friend.SpecialFriend.NONE : new CardFriend(card("SA")),
        mightyPlayed ? NoFriend.INSTANCE : UnrevealedFriend.INSTANCE,
        List.of(first), List.of(p(0, "D10"), p(1, "D4")));
  }
}
