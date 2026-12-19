package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.View;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class OppositionNextPositionTest {

  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test
  void keepsEitherEarlyOppositionLeaderWithAResponseBehindBothAllies() {
    for (int winner : List.of(0, 1)) {
      assertEquals(card("DJ"), policy.choose(side(2, winner)).card());
    }
  }

  @Test
  void leavesTheExistingChoiceWhenBothLeadersLeaveOppositionLast() {
    var decision = policy.recommend(side(1, 0));
    assertEquals(card("DJ"), decision.action().card());
    assertFalse(decision.reason().contains("다음 구에 주공과 프렌드 뒤"));
  }

  @Test
  void overtakesToPutAnOppositionSeatBehindBothAllies() {
    for (Trump trump : List.of(Trump.HEART, Trump.NO_TRUMP)) {
      var position = side(trump, 1, 3);
      var decision = policy.recommend(position);
      assertEquals(card("DK"), decision.action().card(), decision.reason());
      assertTrue(decision.reason().contains("다음 구에 주공과 프렌드 뒤"));
    }
  }

  @Test
  void preservesAConfirmedSideMasterBeforeImprovingPosition() {
    var first = row(1, Trump.HEART, p(1, "C2"), p(2, "C3"), p(3, "C4"),
        p(4, "C5"), p(0, "HA"));
    var second = row(2, Trump.HEART, p(0, "DA"), p(1, "D7"), p(2, "D8"),
        p(3, "D9"), p(4, "D5"));
    var position = view(4, 1, Trump.HEART, 15, "D10 DK H3 S2 S3 C6 C7 C8",
        "", new CardFriend(card("C3")), new RevealedFriend(new Seat(2)), List.of(first, second),
        List.of(p(0, "D2"), p(1, "D3"), p(2, "D4"), p(3, "DJ")));
    var decision = policy.recommend(position);
    assertEquals(card("D10"), decision.action().card(), decision.reason());
    assertFalse(decision.reason().contains("다음 구에 주공과 프렌드 뒤"));
  }

  @Test
  void aPriorRuffBeatsBothDiamondsAndLeavesTheExistingChoice() {
    var position = view(4, 1, Trump.HEART, 15, "DJ DK H3 S2 S3 C6 C7 C8 D6",
        "", new CardFriend(card("C3")), new RevealedFriend(new Seat(2)), previous(Trump.HEART, 1),
        List.of(p(0, "D2"), p(1, "D3"), p(2, "D4"), p(3, "H2")));
    var decision = policy.recommend(position);
    assertEquals(card("DJ"), decision.action().card(), decision.reason());
    assertFalse(decision.reason().contains("다음 구에 주공과 프렌드 뒤"));
  }

  @Test
  void doesNotChangeTheCardWhenSomeoneStillHasToPlay() {
    var position = view(3, 1, Trump.HEART, 15, "DJ DK H3 S2 S3 C6 C7 C8 D6",
        "", new CardFriend(card("C3")), new RevealedFriend(new Seat(2)), previous(Trump.HEART, 1),
        List.of(p(0, "DQ"), p(1, "D2"), p(2, "D3")));
    var decision = policy.recommend(position);
    assertFalse(decision.reason().contains("다음 구에 주공과 프렌드 뒤"));
  }

  @Test
  void leavesTheLastTrickAndUnrevealedTeamToTheUsualPolicy() {
    var current = List.of(p(0, "DQ"), p(1, "D2"), p(2, "D3"), p(3, "D4"));
    var played =
        List.of(
            row(1, Trump.HEART, p(1, "C4"), p(2, "C3"), p(3, "C5"), p(4, "C6"), p(0, "CA")),
            row(2, Trump.HEART, p(0, "CK"), p(1, "C7"), p(2, "C8"), p(3, "C9"), p(4, "C10")),
            row(3, Trump.HEART, p(0, "SA"), p(1, "S6"), p(2, "S7"), p(3, "S8"), p(4, "JK")),
            row(4, Trump.HEART, p(0, "SK"), p(1, "S9"), p(2, "S10"), p(3, "SJ"), p(4, "SQ")),
            row(5, Trump.HEART, p(0, "HA"), p(1, "H2"), p(2, "H3"), p(3, "H4"), p(4, "H5")),
            row(6, Trump.HEART, p(0, "HK"), p(1, "H6"), p(2, "H7"), p(3, "H8"), p(4, "H9")),
            row(7, Trump.HEART, p(0, "HQ"), p(1, "HJ"), p(2, "H10"), p(3, "S5"), p(4, "C2")),
            row(8, Trump.HEART, p(0, "DA"), p(1, "D5"), p(2, "D6"), p(3, "D7"), p(4, "D8")),
            row(9, Trump.HEART, p(0, "CQ"), p(1, "CJ"), p(2, "D9"), p(3, "D10"), p(4, "DJ")));
    var last = view(4, 1, Trump.HEART, 15, "DK", "", new CardFriend(card("C3")),
        new RevealedFriend(new Seat(2)), played, current);
    var decision = policy.recommend(last);
    assertEquals(card("DK"), decision.action().card());
    assertFalse(decision.reason().contains("다음 구에 주공과 프렌드 뒤"));

    var disclosed = side(1, 3);
    var hidden = view(4, 1, Trump.HEART, 15, "DJ DK H3 S2 S3 C6 C7 C8 D6",
        "", new CardFriend(card("SA")), UnrevealedFriend.INSTANCE, previous(Trump.HEART, 1),
        disclosed.trick());
    assertFalse(policy.recommend(hidden).reason().contains("다음 구에 주공과 프렌드 뒤"));
  }

  static View side(int declarer, int winner) {
    return side(Trump.HEART, declarer, winner);
  }

  static View side(Trump trump, int declarer, int winner) {
    var table = new java.util.ArrayList<mighty.game.trick.PublicPlay>();
    int low = 2;
    for (int seat = 0; seat < 4; seat++) {
      table.add(p(seat, seat == winner ? "DQ" : "D" + low++));
    }
    return view(4, declarer, trump, 15, "DJ DK H3 S2 S3 C6 C7 C8 D6",
        "", new CardFriend(card("C3")), new RevealedFriend(new Seat(declarer + 1)),
        previous(trump, declarer), table);
  }

  private static List<mighty.game.trick.PublicTrick> previous(Trump trump, int declarer) {
    return List.of(declarer == 1
        ? row(1, trump, p(1, "C2"), p(2, "C3"), p(3, "C4"), p(4, "C5"), p(0, "C9"))
        : row(1, trump, p(2, "C2"), p(3, "C3"), p(4, "C4"), p(0, "C9"), p(1, "C5")));
  }
}
