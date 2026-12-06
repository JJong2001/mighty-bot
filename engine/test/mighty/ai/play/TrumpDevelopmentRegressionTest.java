package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.*;
import mighty.game.friend.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class TrumpDevelopmentRegressionTest {
  @Test
  void trumpAceRequestPrecedesSpendingTheMightyNeededForDevelopment() {
    var v =
        view(
            0,
            0,
            Trump.SPADE,
            20,
            "S3 S5 S8 S9 S10 DK DA HA HK JK",
            "C3 C6 HJ",
            new CardFriend(card("SA")),
            UnrevealedFriend.INSTANCE,
            List.of(),
            List.of());
    assertEquals(card("DA"), mighty.game.rule.Rules.mighty(v.contract().trump()));
    var route =
        mighty.ai.planning.SuitFriendPlan.choose(
            mighty.ai.bidding.BiddingHand.from(v.hand()),
            mighty.data.CardParser.parseList("C3 C6 HJ"),
            v.contract().trump());
    assertTrue(route.isPresent(), "기루 개발 프렌드 계획 누락");
    assertEquals(v.friendSelection(), route.orElseThrow().selection());
    var chain = new ArrayList<TurnTrace>();
    var recommendation = new RulePlayPolicy().recommend(v, chain::add);
    assertFalse(chain.isEmpty());
    // 초구 기루 선출은 금지이므로 일반 사이드로 선을 잡되 마이티를 먼저 소비하지 않습니다.
    assertEquals(card("DK"), recommendation.action().card(), recommendation.reason());
    var first = row(1, Trump.SPADE, p(0, "DK"), p(1, "D2"), p(2, "D3"), p(3, "D4"), p(4, "D5"));
    var next =
        view(
            0,
            0,
            Trump.SPADE,
            20,
            "S3 S5 S8 S9 S10 DA HA HK JK",
            "C3 C6 HJ",
            v.friendSelection(),
            UnrevealedFriend.INSTANCE,
            List.of(first),
            List.of());
    assertEquals(card("S3"), new RulePlayPolicy().choose(next).card());
    var friendView =
        new mighty.game.observation.FriendView(
            v.self(), v.contract(), v.hand(), mighty.data.CardParser.parseList("C3 C6 HJ"));
    assertEquals(
        new CardFriend(card("SA")),
        new mighty.ai.preparation.RuleFriendPolicy().choose(friendView));
  }

  @Test
  void theEvaluatedTrumpRequestActuallyReceivesMightyOnTheReturnedSuit() {
    var history =
        List.of(
            row(1, Trump.SPADE, p(0, "DK"), p(1, "D2"), p(2, "D3"), p(3, "D4"), p(4, "D5")),
            row(2, Trump.SPADE, p(0, "S3"), p(1, "SA"), p(2, "S2"), p(3, "S4"), p(4, "S6")));
    var v =
        view(
            0,
            0,
            Trump.SPADE,
            20,
            "S5 S8 S9 S10 DA HA HK JK",
            "C3 C6 HJ",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            history,
            List.of(p(1, "S7"), p(2, "SJ"), p(3, "SQ"), p(4, "SK")));
    var recommendation = new RulePlayPolicy().recommend(v);
    assertEquals(card("DA"), recommendation.action().card(), recommendation.reason());
  }
}
