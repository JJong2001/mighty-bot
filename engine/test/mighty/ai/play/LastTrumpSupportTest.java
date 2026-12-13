package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import mighty.game.Seat;
import mighty.game.action.JokerLead;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.View;
import mighty.game.round.ChipEvaluation;
import mighty.game.trick.PublicPlay;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class LastTrumpSupportTest {

  @Test
  void keepsTheLastOutsideTrumpInPlayWhenAFriendRuffCanSaveTheContract() {
    var view = position(19);
    var policy = new RulePlayPolicy();
    assertEquals(card("HK"), policy.usualDecision(view).action().card());
    assertEquals(card("C8"), policy.choose(view).card());
  }

  @Test
  void drawsTheLastOutsideTrumpWhenNormalPlayCanMeetTheContract() {
    var view = position(13);
    var policy = new RulePlayPolicy();
    assertEquals(card("HK"), policy.usualDecision(view).action().card());
    assertEquals(card("HK"), policy.choose(view).card());
  }

  @Test
  void considersASingleBlockedSuit() {
    var view = position(19, "HK HQ HJ H10 DA DK C8");
    var facts = new PlayFacts(view);
    var draw = facts.legalActions().stream().filter(a -> a.card().equals(card("HK")))
        .findFirst().orElseThrow();
    var leads = LastTrumpSupport.candidates(view, facts, facts.legalActions(), draw);
    assertEquals(List.of(card("C8")), leads.stream().map(a -> a.card()).toList());
  }

  @Test
  void considersTheLossesWhenOppositionHasTheTrump() {
    var comparison = new HonorGambleTrial.RuffComparison();
    comparison.add(false, true, true, 20);
    comparison.add(false, false, false, -6);
    comparison.add(false, false, false, -6);
    comparison.add(false, false, false, -6);
    comparison.add(false, false, false, -6);
    assertFalse(comparison.preferSide());
    comparison.add(false, true, true, 20);
    assertFalse(comparison.preferSide());
    comparison.add(false, true, true, 20);
    assertTrue(comparison.preferSide());
  }

  @Test
  void preservesTheRuffWithPublicChipBalances() {
    var view = position(19);
    var seats = view.context().playOrder().seats();
    var balances = seats.stream().collect(java.util.stream.Collectors.toMap(s -> s, s -> 40));
    try (var scope = ChipEvaluation.bind(new ChipEvaluation.Table(seats, balances, 0), view.self())) {
      assertEquals(card("C8"), new RulePlayPolicy().choose(view).card());
    }
  }

  private static View position(int points) {
    return position(points, "HK HQ HJ H10 DQ D3 C8");
  }

  private static View position(int points, String hand) {
    var trump = Trump.HEART;
    var friend = new Seat(2);
    // 남은 H7의 위치는 공개되지 않았고 프렌드가 클로버를 가지고 있는지도 아직 모릅니다.
    var history =
        List.of(
            row(1, trump, p(0, "C2"), p(1, "C10"), p(2, "SA"), p(3, "C6"), p(4, "C4")),
            row(
                2,
                trump,
                new PublicPlay(friend, new JokerLead(Suit.HEART)),
                p(3, "H3"),
                p(4, "H5"),
                p(0, "H9"),
                p(1, "H8")),
            row(3, trump, p(2, "H4"), p(3, "D4"), p(4, "H6"), p(0, "HA"), p(1, "S5")));
    return view(
        0,
        0,
        trump,
        points,
        hand,
        "H2 S2 S3",
        new CardFriend(card("SA")),
        new RevealedFriend(friend),
        history,
        List.of());
  }
}
