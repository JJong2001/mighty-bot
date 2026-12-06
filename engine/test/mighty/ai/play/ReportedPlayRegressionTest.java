package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.*;
import mighty.game.friend.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class ReportedPlayRegressionTest {
  @Test
  void declarerUsesAReturnOpportunityWithKingOrJokerWithoutAssumingMightyOwnership() {
    // 첫구 프렌드로 A 지원과 공개 팀을 구성합니다. 미소진 마이티의 실제 소유자는 정하지 않습니다.
    var history =
        List.of(row(1, Trump.HEART, p(3, "C2"), p(4, "C4"), p(0, "CA"), p(1, "C5"), p(2, "C6")));
    var v =
        view(
            3,
            3,
            Trump.HEART,
            16,
            "HK H4 H5 H8 JK S2 S3 D2 D3",
            "C7 D7 S7",
            SpecialFriend.FIRST_TRICK,
            new RevealedFriend(new Seat(0)),
            history,
            List.of(p(0, "H10"), p(1, "HJ"), p(2, "H6")));
    var traces = new ArrayList<TurnTrace>();
    var decision = new RulePlayPolicy().recommend(v, traces::add);
    assertFalse(v.hand().contains(card("SA")));
    assertTrue(
        Set.of(card("HK"), Joker.INSTANCE).contains(decision.action().card()), decision.reason());
  }

  @Test
  void spentMightyFriendDoesNotRepeatAStaleSideRequestIntoKnownRuff() {
    var history =
        List.of(
            row(1, Trump.HEART, p(0, "D2"), p(1, "SA"), p(2, "D3"), p(3, "D4"), p(4, "D5")),
            row(2, Trump.HEART, p(1, "C2"), p(2, "C3"), p(3, "C4"), p(4, "C5"), p(0, "CA")),
            row(3, Trump.HEART, p(0, "D6"), p(1, "DA"), p(2, "H2"), p(3, "D7"), p(4, "D8")));
    // 반복 문양에서 이미 야당 간이 확인됐고 프렌드가 다음에 선을 먹은 대표 상황입니다.
    var fourth = row(4, Trump.HEART, p(2, "S2"), p(3, "S3"), p(4, "S4"), p(0, "S5"), p(1, "SK"));
    var all = new ArrayList<>(history);
    all.add(fourth);
    var v =
        view(
            1,
            0,
            Trump.HEART,
            16,
            "D9 D10 C6 C7 S6 S7",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            all,
            List.of());
    assertFalse(mighty.ai.play.friend.FriendReturnSafety.allows(Suit.DIAMOND, v, new PlayFacts(v)));
    var chosen = new RulePlayPolicy().recommend(v);
    assertNotEquals(Suit.DIAMOND, ((StandardCard) chosen.action().card()).suit(), chosen.reason());
  }

  @Test
  void mightyFriendWithoutTrumpsDoesNotCashTheOldSideTopIntoKnownRuffOnThirdTrick() {
    var history =
        List.of(
            row(1, Trump.HEART, p(0, "D2"), p(1, "SA"), p(2, "H2"), p(3, "D3"), p(4, "D4")),
            row(2, Trump.HEART, p(1, "CA"), p(2, "C2"), p(3, "C3"), p(4, "C4"), p(0, "C5")));
    var v =
        view(
            1,
            0,
            Trump.HEART,
            16,
            "DA D5 D6 D7 C6 C7 S2 S3",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            history,
            List.of());
    var recommendation = new RulePlayPolicy().recommend(v);
    assertNotEquals(
        Suit.DIAMOND,
        ((StandardCard) recommendation.action().card()).suit(),
        recommendation.reason());
  }

  @Test
  void anEarlierDeclarerLeadDoesNotAutomaticallyReserveEveryBlockedSidePoint() {
    var history =
        List.of(
            row(1, Trump.HEART, p(0, "C2"), p(1, "SA"), p(2, "C3"), p(3, "C4"), p(4, "C5")),
            row(2, Trump.HEART, p(1, "S6"), p(2, "S7"), p(3, "S8"), p(4, "S9"), p(0, "SK")));
    var v =
        view(
            4,
            0,
            Trump.HEART,
            16,
            "C8 CJ CQ S3 S4 H2 H3 H4",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            history,
            List.of(p(0, "D2"), p(1, "S2"), p(2, "DA"), p(3, "D3")));
    var recommendation = new RulePlayPolicy().recommend(v);
    assertTrue(
        Set.of(card("CJ"), card("CQ")).contains(recommendation.action().card()),
        recommendation.reason());
  }

  @Test
  void unspentMightyInTheFriendsOwnHandIsNotADeclarerRecoveryRoute() {
    var history =
        List.of(
            row(1, Trump.HEART, p(0, "D2"), p(1, "DA"), p(2, "D3"), p(3, "D4"), p(4, "D5")),
            row(2, Trump.HEART, p(1, "CA"), p(2, "C2"), p(3, "C3"), p(4, "C4"), p(0, "C5")));
    var v =
        view(
            1,
            0,
            Trump.HEART,
            16,
            "SA D6 D7 D8 C6 C7 S2 S3",
            "",
            new CardFriend(card("SA")),
            UnrevealedFriend.INSTANCE,
            history,
            List.of());
    var recommendation = new RulePlayPolicy().recommend(v);
    assertNotEquals(
        Suit.DIAMOND,
        ((StandardCard) recommendation.action().card()).suit(),
        recommendation.reason());
  }

  @Test
  void inferredMightyFriendReturnStillOffersOrdinaryOrJokerRecovery() {
    // 일반 A 지원자는 아직 마이티를 공개하지 않았다는 별도 가정입니다.
    var history =
        List.of(row(1, Trump.HEART, p(3, "C2"), p(4, "C4"), p(0, "CA"), p(1, "C5"), p(2, "C6")));
    var v =
        view(
            3,
            3,
            Trump.HEART,
            16,
            "HK H4 H5 H8 JK S2 S3 D2 D3",
            "C7 D7 S7",
            new CardFriend(card("SA")),
            UnrevealedFriend.INSTANCE,
            history,
            List.of(p(0, "H10"), p(1, "HJ"), p(2, "H6")));
    var decision = new RulePlayPolicy().recommend(v);
    assertTrue(
        Set.of(card("HK"), Joker.INSTANCE).contains(decision.action().card()), decision.reason());
  }
}
