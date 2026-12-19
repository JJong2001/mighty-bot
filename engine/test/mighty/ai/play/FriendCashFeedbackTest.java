package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Set;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.SpecialFriend;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class FriendCashFeedbackTest {

  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test
  void keepsCashingIndependentNoTrumpTopsAfterFirstSupport() {
    var first = row(1, Trump.NO_TRUMP, p(0, "D2"), p(1, "SA"), p(2, "D3"), p(3, "D4"), p(4, "D5"));
    var second = row(2, Trump.NO_TRUMP, p(1, "CA"), p(2, "C2"), p(3, "C3"), p(4, "C4"), p(0, "C5"));
    var v =
        view(
            1,
            0,
            Trump.NO_TRUMP,
            17,
            "CK HA D6 D7 S2 S3 C6 H2",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            List.of(first, second),
            List.of());
    v = withPriorContract(v, new Bid(16, Trump.DIAMOND));
    assertTrue(Set.of(card("CK"), card("HA")).contains(policy.choose(v).card()));
  }

  @Test
  void keepsPromotedHonorRatherThanAddingItsPointToDeclarersWinner() {
    var nt = Trump.NO_TRUMP;
    var first = row(1, nt, p(0, "CA"), p(1, "C2"), p(2, "C3"), p(3, "C4"), p(4, "C5"));
    var second = row(2, nt, p(0, "CK"), p(1, "C6"), p(2, "C7"), p(3, "C8"), p(4, "C9"));
    for (String special : List.of("JK", "SA")) {
      var v = withPriorContract(view(4, 0, nt, 17, special + " CQ D6 D7 D8 S3 S4 S5",
          "", new CardFriend(card(special)), mighty.game.friend.UnrevealedFriend.INSTANCE,
          List.of(first, second), List.of(p(0, "HA"), p(1, "H2"), p(2, "H3"), p(3, "H4"))),
          new Bid(16, Trump.DIAMOND));
      assertTrue(policy.recommend(v).reason().contains("승격시킨 사이드 탑"), special);
      assertNotEquals(card("CQ"), policy.choose(v).card(), special);
    }
  }

  @Test
  void cashesSideWinnersAndThenReturnsTheAnnouncedSuitAfterEitherSpecial() {
    var nt = Trump.NO_TRUMP;
    var first = row(1, nt, p(0, "CA"), p(1, "C2"), p(2, "C3"), p(3, "C4"), p(4, "C5"));
    var second = row(2, nt, p(0, "CK"), p(1, "C6"), p(2, "C7"), p(3, "C8"), p(4, "C9"));
    var fourth = row(4, nt, p(1, "HA"), p(2, "H2"), p(3, "H3"), p(4, "H4"), p(0, "S2"));
    var fifth = row(5, nt, p(1, "CQ"), p(2, "C10"), p(3, "CJ"), p(4, "H5"), p(0, "S3"));
    for (String special : List.of("JK", "SA")) {
      var call = row(3, nt, p(0, "D2"), p(1, special), p(2, "D3"), p(3, "D4"), p(4, "D5"));
      var history = new java.util.ArrayList<>(List.of(first, second, call));
      var friend = new CardFriend(card(special));
      var status = new RevealedFriend(new Seat(1));
      var prior = new Bid(16, Trump.DIAMOND);
      var beforeCash = withPriorContract(view(1, 0, nt, 17, "HA CQ D6 D7 S5 S6 S7",
          "", friend, status, history, List.of()), prior);
      assertEquals(card("HA"), policy.choose(beforeCash).card(), special);
      history.add(fourth);
      var afterFirstCash = withPriorContract(view(1, 0, nt, 17, "CQ D6 D7 S5 S6 S7",
          "", friend, status, history, List.of()), prior);
      assertEquals(card("CQ"), policy.choose(afterFirstCash).card(), special);
      history.add(fifth);
      var returnState = withPriorContract(view(1, 0, nt, 17, "D6 D7 S5 S6 S7",
          "", friend, status, history, List.of()), prior);
      var returnStateDecision = policy.recommend(returnState);
      assertEquals(card("D7"), returnStateDecision.action().card(), special);
      assertTrue(returnStateDecision.reason().contains("공개적으로 요청한"), special);
    }
  }

  @Test
  void avoidsRepeatingOpeningFriendSuitWhileOppositionCanRuff() {
    var first = row(1, Trump.HEART, p(0, "D2"), p(1, "DA"), p(2, "D3"), p(3, "D4"), p(4, "D5"));
    var v =
        view(
            1,
            0,
            Trump.HEART,
            15,
            "DK H3 H5 C2 C4 S2 S3 C6 H2",
            "",
            SpecialFriend.FIRST_TRICK,
            new RevealedFriend(new Seat(1)),
            List.of(first),
            List.of());
    assertNotEquals(Suit.DIAMOND, ((StandardCard) policy.choose(v).card()).suit());
  }

  @Test
  void freshIndependentSideTopIsStillAllowedBeforeTrumpReturn() {
    var first = row(1, Trump.HEART, p(0, "D2"), p(1, "SA"), p(2, "D3"), p(3, "D4"), p(4, "D5"));
    var v =
        view(
            1,
            0,
            Trump.HEART,
            15,
            "SK H2 D8 D9 C6 C5 S4 S3 H3",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            List.of(first),
            List.of());
    assertEquals(card("SK"), policy.choose(v).card());
  }
}
