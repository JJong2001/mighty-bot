package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.friend.*;
import mighty.game.trick.PublicTrick;
import mighty.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NoTrumpJokerHandoffTest {
  private static final Trump NT = Trump.NO_TRUMP;
  private static final CardFriend CALL = new CardFriend(Joker.INSTANCE);
  private final RulePlayPolicy policy = new RulePlayPolicy();
  private final PublicTrick first =
      row(1, NT, p(0, "CA"), p(1, "C2"), p(2, "C3"), p(3, "C4"), p(4, "C5"));
  private final PublicTrick second =
      row(2, NT, p(0, "D2"), p(1, "DK"), p(2, "D3"), p(3, "D4"), p(4, "DA"));

  @Test
  void jokerIsNeededToKeepTheOnlyReturnCard() {
    var v = view(4, 0, NT, 15, "DA JK H7 H8 C7 C8 S4 S5 S6", "",
        CALL, UnrevealedFriend.INSTANCE, List.of(first), second.cards().subList(0, 4));
    assertEquals(card("JK"), policy.choose(v).card());
  }

  @Test
  void aDifferentReturnDoesNotIdentifyTheJoker() {
    var third = row(3, NT, p(4, "S6"), p(0, "SK"), p(1, "S2"), p(2, "S3"), p(3, "S4"));
    var v = withPriorContract(view(0, 0, NT, 17, "C6 SA HK HQ HJ H10 H9", "D5 D6 D7",
        CALL, UnrevealedFriend.INSTANCE, List.of(first, second, third), List.of()),
        new Bid(16, Trump.HEART));
    assertTrue(NoTrumpExtraSupport.probableJoker(v).isEmpty());
  }

  @Test
  void keepsTheJokerForAnUnannouncedFifteenWithAnotherDiamond() {
    var v = view(4, 0, NT, 15, "DA D7 JK H8 C7 C8 S4 S5 S6", "",
        CALL, UnrevealedFriend.INSTANCE, List.of(first), second.cards().subList(0, 4));
    assertEquals(card("DA"), policy.choose(v).card());
  }

  @ParameterizedTest
  @ValueSource(ints = {15, 16, 17, 18, 19, 20})
  void answersTheSameCallByContract(int points) {
    var v = withPriorContract(view(4, 0, NT, points, "DA JK H7 H8 C7 C8 S4 S5 S6", "",
        CALL, UnrevealedFriend.INSTANCE, List.of(first), second.cards().subList(0, 4)),
        new Bid(points - 1, Trump.HEART));
    var result = policy.recommend(v);
    assertEquals(card(points == 20 ? "JK" : "DA"), result.action().card(), result::reason);
  }

  @ParameterizedTest
  @ValueSource(ints = {15, 16, 17, 18, 19})
  void returnsHeartsAndCanStillTakeAnotherLoss(int points) {
    var prior = new Bid(points - 1, Trump.HEART);
    var v = withPriorContract(view(4, 0, NT, points, "JK H7 H8 C7 C8 S4 S5 S6", "",
        CALL, UnrevealedFriend.INSTANCE, List.of(first, second), List.of()), prior);
    var response = policy.recommend(v);
    assertEquals(card("H8"), response.action().card(), response::reason);
    var third = row(3, NT, p(4,"H8"), p(0,"HA"), p(1,"H2"), p(2,"H3"), p(3,"H4"));
    var fourth = List.of(p(0,"C6"), p(1,"CK"), p(2,"C9"), p(3,"CJ"));
    var next = withPriorContract(view(4, 0, NT, points, "JK H7 C7 C8 S4 S5 S6", "",
        CALL, UnrevealedFriend.INSTANCE, List.of(first, second, third), fourth), prior);
    var decision = policy.recommend(next);
    assertEquals(card("JK"), decision.action().card(), decision::reason);
    var declarer = withPriorContract(view(0, 0, NT, points, "C6 SA HK HQ HJ H10 H9", "D5 D6 D7",
        CALL, UnrevealedFriend.INSTANCE, List.of(first, second, third), List.of()), prior);
    var teams = new PlayFacts(declarer).teams();
    assertTrue(teams.isLikelyAlly(new Seat(4)));
    assertFalse(teams.isAlly(new Seat(4)));
    assertEquals(card("C6"), policy.choose(declarer).card());
  }
}
