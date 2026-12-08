package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import mighty.game.Seat;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.View;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class DeclarerSecuredFriendTrumpTest {
  private static View position(boolean lastToPlay, String hand) {
    int declarer = lastToPlay ? 1 : 0;
    int other = lastToPlay ? 0 : 1;
    return view(
        declarer, declarer, Trump.HEART, 16, hand, "HJ JK C8",
        new CardFriend(card("CA")), new RevealedFriend(new Seat(3)),
        List.of(
            lastToPlay
                ? row(1, Trump.HEART, p(1, "D5"), p(2, "D4"), p(3, "DJ"), p(4, "DK"), p(0, "D2"))
                : row(1, Trump.HEART, p(0, "D5"), p(1, "D2"), p(2, "D4"), p(3, "DJ"), p(4, "DK")),
            row(2, Trump.HEART, p(4, "S9"), p(0, lastToPlay ? "SJ" : "SQ"),
                p(1, lastToPlay ? "SQ" : "SJ"),
                p(2, "SA"), p(3, "S5"))),
        lastToPlay
            ? List.of(p(2, "C7"), p(3, "CA"), p(4, "CK"), p(other, "C5"))
            : List.of(p(2, "C7"), p(3, "CA"), p(4, "CK")));
  }

  @Test
  void declarerKeepsTrumpAceWhenTheFriendsSideAceHasAlreadyWon() {
    var v = position(true, "HA D3 H7 S8 H3 D7 S10 D10");
    var policy = new RulePlayPolicy();
    assertEquals(card("D7"), policy.choose(v).card());
    assertEquals(card("D7"), policy.chooseForContractTrial(v).card());
  }

  @Test
  void keepsTrumpAsAnOptionWhenAnOpponentBehindCanRuff() {
    var v = position(false, "HA D3 H7 S8 H3 D7 S10 D10");
    var facts = new PlayFacts(v);
    assertFalse(facts.isSecured(facts.currentWinner().orElseThrow()));
    var trace = new ArrayList<TurnTrace>();
    new RulePlayPolicy().recommend(v, trace::add);
    assertTrue(trace.get(0).resources().stream().anyMatch(c -> c.action().card().equals(card("HA"))));
  }

  @Test
  void allowsTrumpWhenEveryLegalPlaySpendsTrump() {
    var v = position(true, "HA H2 H3 H4 H5 H6 H7 H8");
    var trace = new ArrayList<TurnTrace>();
    new RulePlayPolicy().recommend(v, trace::add);
    assertFalse(trace.get(0).resources().isEmpty());
    assertEquals(trace.get(0).legal().size(), trace.get(0).resources().size());
  }

  // 같은 합법 진행에서 주공의 J/A와 야당이 5구에 낸 A/J만 맞바꿉니다.
  private static View endgame(String ownTrump, String spentTrump) {
    var trump = Trump.HEART;
    return view(
        0, 0, trump, 16, "S4 " + ownTrump, "S10 C5 DA",
        new CardFriend(card("CA")), new RevealedFriend(new Seat(1)),
        List.of(
            row(1, trump, p(0, "S8"), p(1, "S3"), p(2, "S5"), p(3, "SK"), p(4, "SJ")),
            row(2, trump, p(3, "CQ"), p(4, "C10"), p(0, "CK"), p(1, "C4"), p(2, "CJ")),
            row(3, trump, p(0, "DK"), p(1, "D5"), p(2, "D7"), p(3, "DQ"), p(4, "D4")),
            row(4, trump, p(0, "HQ"), p(1, "H9"), p(2, "H4"), p(3, "H8"), p(4, "H5")),
            row(5, trump, p(0, "H3"), p(1, "H2"), p(2, spentTrump), p(3, "SA"), p(4, "H6")),
            row(6, trump, p(3, "S9"), p(4, "S7"), p(0, "S2"), p(1, "H7"), p(2, "C3")),
            row(7, trump, p(1, "D9"), p(2, "D10"), p(3, "D8"), p(4, "JK"), p(0, "C7")),
            row(8, trump, p(4, "S6"), p(0, "SQ"), p(1, "H10"), p(2, "DJ"), p(3, "D6"))),
        List.of(p(1, "CA"), p(2, "C6"), p(3, "C8"), p(4, "C9")));
  }

  @Test
  void savesDoomedTrumpPointOnlyAfterComparingBothLastTricks() {
    var v = endgame("HJ", "HA");
    var policy = new RulePlayPolicy();
    var traces = new ArrayList<TurnTrace>();
    assertEquals(card("HJ"), policy.recommend(v, traces::add).action().card());
    assertEquals(card("HJ"), policy.chooseForContractTrial(v).card());
    assertTrue(traces.get(0).revisions().stream().anyMatch(
        r -> r.stage().equals("마지막 강제 제출 전개 비교")
            && r.before().card().equals(card("S4"))
            && r.after().card().equals(card("HJ"))));
  }

  @Test
  void keepsTrumpAceWhenOvertakingCanLosePointsOnTheLastTrick() {
    var v = endgame("HA", "HJ");
    var policy = new RulePlayPolicy();
    assertEquals(card("S4"), policy.choose(v).card());
    assertEquals(card("S4"), policy.chooseForContractTrial(v).card());
  }
}
