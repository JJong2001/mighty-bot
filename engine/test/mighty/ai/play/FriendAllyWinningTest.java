package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import mighty.game.Role;
import mighty.game.Seat;
import mighty.game.action.JokerLead;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.SpecialFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.NonDeclarerInfo;
import mighty.game.observation.View;
import mighty.game.trick.PublicPlay;
import mighty.game.trick.PublicTrick;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

/** 유형 H: 자기 손패·당시 공개된 카드·프렌드 공개 상태만으로 재현합니다. */
class FriendAllyWinningTest {
  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test
  void game12DoesNotRuffDeclarersWinningCard() {
    var trump = Trump.CLUB;
    var history = history(trump);
    var v =
        view(
            3,
            4,
            trump,
            17,
            "C5 CQ C8 DJ D7 D10 SA JK S2 D4",
            "",
            new CardFriend(card("SA")),
            UnrevealedFriend.INSTANCE,
            history,
            plays("4:HA 0:H6 1:H3 2:HQ"));
    assertAllyProtected(v, "DJ");
  }

  @Test
  void game47DoesNotRuffDeclarersWinningCard() {
    var trump = Trump.CLUB;
    var history = history(trump);
    var v =
        view(
            4,
            0,
            trump,
            16,
            "CK C2 SA D9 DJ SQ S4 S6 D5 SK",
            "",
            new CardFriend(card("SA")),
            UnrevealedFriend.INSTANCE,
            history,
            plays("0:HA 1:H6 2:H3 3:H4"));
    assertAllyProtected(v, "DJ");
  }

  @Test
  void game288DoesNotRuffDeclarersWinningCard() {
    var trump = Trump.DIAMOND;
    var history = history(trump);
    var v =
        view(
            4,
            0,
            trump,
            17,
            "S9 C8 SA S6 S2 S8 C7 S7 D3 C6",
            "",
            new CardFriend(card("SA")),
            UnrevealedFriend.INSTANCE,
            history,
            plays("0:HA 1:H5 2:H4 3:H6"));
    assertAllyProtected(v, "S2");
  }

  @Test
  void game327DoesNotRuffDeclarersWinningCard() {
    var trump = Trump.SPADE;
    var history =
        history(
            trump,
            "3:D10 4:D3 0:D6 1:D2 2:DQ",
            "2:SA 3:S10 4:H6 0:S5 1:S2",
            "2:SK 3:SJ 4:H8 0:S9 1:D5",
            "2:SQ 3:S3 4:H9 0:D7 1:H2",
            "2:H3 3:S6 4:HA 0:H7 1:H5",
            "3:DA 4:D4 0:D9 1:C2 2:D8",
            "3:JK:D 4:DJ 0:C7 1:C8 2:H10");
    var v =
        view(
            2,
            3,
            trump,
            16,
            "CA C9 S4",
            "",
            SpecialFriend.FIRST_TRICK,
            new RevealedFriend(new Seat(2)),
            history,
            plays("3:DK 4:C5 0:C4 1:C3"));
    assertAllyProtected(v, "CA");
  }

  @Test
  void game445DoesNotRuffDeclarersWinningCard() {
    var trump = Trump.CLUB;
    var history =
        history(
            trump,
            "0:HA 1:H10 2:H9 3:HJ 4:H2",
            "0:C9 1:SA 2:C8 3:C3 4:C2",
            "1:CJ 2:JK 3:C5 4:SJ 0:C10");
    var v =
        view(
            1,
            0,
            trump,
            17,
            "C6 D8 HK H6 HQ H7 C4",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            history,
            plays("2:SQ 3:S6 4:S4 0:SK"));
    assertAllyProtected(v, "HQ");
  }

  @Test
  void takesLeadWhenPromotedRunWouldOtherwiseBeStranded() {
    String own = "S7 S9 C2";
    var current = List.of(p(0, "S8"));
    // 미소모 상대 패를 지정하지 않고 공개 카운팅만 구성합니다.
    var publicHistory =
        countedHistory(Trump.NO_TRUMP, own, "", "SA SK SQ SJ S10 JK", "S2", current, null);
    var v =
        view(
            1,
            0,
            Trump.NO_TRUMP,
            17,
            own,
            "",
            new CardFriend(card("C2")),
            UnrevealedFriend.INSTANCE,
            publicHistory,
            current);
    var facts = new PlayFacts(v);
    assertTrue(facts.allyWinning());
    assertTrue(facts.isSuitTop(card("S9")));
    assertTrue(facts.isSuitTop(card("S7")));
    assertEquals(card("S9"), policy.choose(v).card());
  }

  @Test
  void supportsAllyWhenOppositionBehindCanOvertake() {
    var v =
        view(
            1,
            0,
            Trump.SPADE,
            16,
            "HA H2 D2 D3 D4 C2 C4 S2 S3 S4",
            "",
            new CardFriend(card("D2")),
            UnrevealedFriend.INSTANCE,
            List.of(),
            List.of(p(0, "H10")));
    var facts = new PlayFacts(v);
    assertTrue(facts.allyWinning());
    assertFalse(facts.isSecured(facts.currentWinner().orElseThrow()));
    assertTrue(facts.remainingSeats().stream().anyMatch(s -> !facts.teams().isAlly(s)));
    assertEquals(card("HA"), policy.choose(v).card());
  }

  private void assertAllyProtected(View v, String suggestedPassingCard) {
    var facts = new PlayFacts(v);
    assertEquals(Role.FRIEND, v.role());
    assertInstanceOf(NonDeclarerInfo.class, v.privateInfo());
    assertTrue(facts.allyWinning());
    assertEquals(v.context().declarer(), facts.currentWinner().orElseThrow().seat());
    assertTrue(facts.remainingSeats().isEmpty());
    // 사용자 추천도 합법적인 비승리 카드임을 확인하되, 기존 버림 순위는 바꾸지 않습니다.
    assertTrue(
        facts.legalActions().stream().anyMatch(a -> a.card().equals(card(suggestedPassingCard))));
    assertTrue(
        facts.passingActions(facts.legalActions()).stream()
            .anyMatch(a -> a.card().equals(card(suggestedPassingCard))));
    var action = policy.choose(v);
    assertTrue(facts.legalActions().contains(action));
    java.util.function.Consumer<mighty.game.action.Action> preserveLead = candidate ->
        assertFalse(facts.winningActions().contains(candidate), "이미 이긴 주공의 선을 빼앗지 않습니다.");
    if (v.self().equals(new Seat(3)) && v.context().declarer().equals(new Seat(4))) {
      var overtake = facts.winningActions().stream().filter(facts.legalActions()::contains)
          .findFirst().orElseThrow();
      mighty.testing.PolicyOracleProbe.verify("FR-03 ally overtake", action, overtake, preserveLead);
    } else {
      preserveLead.accept(action);
    }
  }

  private static List<PublicPlay> plays(String encoded) {
    return java.util.Arrays.stream(encoded.split(" "))
        .map(
            token -> {
              var parts = token.split(":", 2);
              int seat = Integer.parseInt(parts[0]);
              if (parts[1].startsWith("JK:")) {
                var suit =
                    switch (parts[1].substring(3)) {
                      case "S" -> Suit.SPADE;
                      case "D" -> Suit.DIAMOND;
                      case "H" -> Suit.HEART;
                      case "C" -> Suit.CLUB;
                      default -> throw new IllegalArgumentException(parts[1]);
                    };
                return new PublicPlay(new Seat(seat), new JokerLead(suit));
              }
              return p(seat, parts[1]);
            })
        .toList();
  }

  private static List<PublicTrick> history(Trump trump, String... encoded) {
    List<PublicTrick> result = new ArrayList<>();
    for (int i = 0; i < encoded.length; i++) {
      result.add(row(i + 1, trump, plays(encoded[i]).toArray(PublicPlay[]::new)));
    }
    return List.copyOf(result);
  }
}
