package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class MightyDrawPlayTest {

  private static final Trump NT = Trump.NO_TRUMP;
  private static final CardFriend FRIEND = new CardFriend(card("JK"));
  private static final FriendStatus HIDDEN = UnrevealedFriend.INSTANCE;
  private static final String REST = "SQ SJ S10 S9 DA D2 HA HK HQ";
  private static final String BURIED = "C5 C6 C7";
  private final RulePlayPolicy policy = new RulePlayPolicy();
  private final mighty.game.trick.PublicTrick first = row(1, NT, p(0, "SK"), p(1, "SA"), p(2, "S2"),
      p(3, "S3"), p(4, "S4"));

  private void expect(View v, String code) {
    assertEquals(card(code), policy.chooseForContractTrial(v).card());
    assertEquals(card(code), policy.choose(v).card());
  }

  @Test
  void continuesUntilMightyAppears() {
    var start = view(0, 0, NT, 17, "SK " + REST, BURIED, FRIEND, HIDDEN, List.of(), List.of());
    expect(start, "S9");
    var won = row(1, NT, p(0, "SK"), p(1, "S8"), p(2, "S2"), p(3, "S3"), p(4, "S4"));
    expect(view(0, 0, NT, 17, REST, BURIED, FRIEND, HIDDEN, List.of(won), List.of()), "SQ");
  }

  @Test
  void ascendingLowWinnersDoNotAskForJoker() {
    var won = row(1, NT, p(0, "S8"), p(1, "S2"), p(2, "S3"), p(3, "S4"), p(4, "S5"));
    expect(view(0, 0, NT, 17, "SK SQ SJ S10 S9 S8 DA D2 HA HK", BURIED, FRIEND, HIDDEN, List.of(),
        List.of()), "S8");
    expect(view(0, 0, NT, 17, "SK SQ SJ S10 S9 DA D2 HA HK", BURIED, FRIEND, HIDDEN, List.of(won),
        List.of()), "S9");
    expect(view(1, 0, NT, 17, "JK S6 DA D3 H3 H4 CK C7 C9", "", FRIEND, HIDDEN, List.of(won),
        List.of(p(0, "S9"))), "S6");
  }

  @Test
  void signalsOnlyWithLegalDiscardAndRecoversDirectlyWhenPossible() {
    expect(view(0, 0, NT, 17, REST, BURIED, FRIEND, new RevealedFriend(new Seat(2)), List.of(first),
        List.of(p(1, "C4"), p(2, "JK"), p(3, "C8"), p(4, "C9"))), "D2");
    expect(view(0, 0, NT, 17, REST, BURIED, FRIEND, HIDDEN, List.of(first),
        List.of(p(1, "H4"), p(2, "H5"), p(3, "H8"), p(4, "H9"))), "HA");
  }

  @Test
  void friendTakesAndReturnsThePublicDiscard() {
    var hand = "D3 D4 H2 H3 C8 C9 C10 CQ";
    expect(
        view(2, 0, NT, 17, "JK " + hand, "", FRIEND, HIDDEN, List.of(first), List.of(p(1, "C4"))),
        "JK");
    var second = row(2, NT, p(1, "C4"), p(2, "JK"), p(3, "C2"), p(4, "C3"), p(0, "D2"));
    expect(view(2, 0, NT, 17, hand, "", FRIEND, new RevealedFriend(new Seat(2)),
        List.of(first, second), List.of()), "D4");
    // 같은 요청에서 높은 패가 바뀌면 실전과 계약 평가 모두 그 패를 먼저 정리한다.
    expect(view(2, 0, NT, 17, hand.replace("D4", "D7"), "", FRIEND, new RevealedFriend(new Seat(2)),
        List.of(first, second), List.of()), "D7");
  }

  @Test
  void doubleSpecialFriendShowsMightyAndReturnsSpade() {
    var hand = "JK S5 D4 H2 H3 C8 C9 C10 CQ";
    expect(view(1, 0, NT, 17, "SA " + hand, "", FRIEND, HIDDEN, List.of(), List.of(p(0, "SK"))),
        "SA");
    expect(view(1, 0, NT, 17, hand, "", FRIEND, HIDDEN, List.of(first), List.of()), "S5");
  }

  @Test
  void behindDeclarerSavesJokerWhenAceAlreadyWins() {
    var opening = row(1, NT, p(0, "SK"), p(1, "S2"), p(2, "S3"), p(3, "S4"), p(4, "SA"));
    var v = view(1, 0, NT, 17, "JK S5 D4 H2 H3 C8 C9 C10 CQ", "", FRIEND, HIDDEN,
        List.of(opening), List.of(p(4, "D8"), p(0, "DA")));
    expect(v, "D4");
  }

  @Test
  void gunForcesJokerWithoutInventingASignal() {
    var gun = new mighty.game.trick.PublicPlay(new Seat(1), new mighty.game.action.StandardPlay(
        (mighty.model.StandardCard) card("C3"), true));
    var v = view(2, 0, NT, 17, "JK S5 D4 H2 H3 C8 C9 C10 CQ", "", FRIEND, HIDDEN,
        List.of(first), List.of(gun));
    var facts = new PlayFacts(v);
    assertTrue(MightyDrawPlay.choose(v, facts, facts.legalActions()).isEmpty());
    expect(v, "JK");
  }

  @Test
  void forcedAceCannotBeReplacedByTheSignal() {
    var v = view(0, 0, NT, 17, "SQ SJ S10 S9 DA D2 HA CA CK", BURIED, FRIEND,
        new RevealedFriend(new Seat(2)), List.of(first),
        List.of(p(1, "H4"), p(2, "JK"), p(3, "H8"), p(4, "H9")));
    expect(v, "HA");
  }

  @Test
  void oppositionWaitsForLoadedPointsUnlessTheContractAlreadyBreaks() {
    String own = "SA S5 S2 D2 D3 H3 H4 CK C7 C9";
    expect(view(1, 0, NT, 17, own, "", FRIEND, HIDDEN, List.of(), List.of(p(0, "SK"))), "S2");
    expect(view(1, 0, NT, 19, own, "", FRIEND, HIDDEN, List.of(), List.of(p(0, "SK"))), "SA");
    expect(view(2, 0, NT, 16, own, "", FRIEND, HIDDEN, List.of(), List.of(p(0, "SK"), p(1, "S10"))),
        "SA");
  }

  @Test
  void ordinaryWinnerDoesNotOverrideTheMightyWhenJokerCanOvertake() {
    var opening = row(1, NT, p(0, "SK"), p(1, "S3"), p(2, "S4"), p(3, "S5"), p(4, "S6"));
    var v = view(3, 0, NT, 16, "SA SJ S2 D2 D3 H3 H4 CK C7", "", FRIEND, HIDDEN,
        List.of(opening), List.of(p(0, "S8"), p(1, "C10"), p(2, "D10")));
    expect(v, "SA");
  }

  @Test
  void ordinaryJokerFriendDoesNotReadAnUnrelatedDiscard() {
    var v = view(1, 0, NT, 17, "JK S5 D4 H2 H3 C8 C9 C10 CQ CA", "", FRIEND, HIDDEN, List.of(),
        List.of(p(0, "H5")));
    var facts = new PlayFacts(v);
    assertTrue(MightyDrawPlay.choose(v, facts, facts.legalActions()).isEmpty());
  }
}
