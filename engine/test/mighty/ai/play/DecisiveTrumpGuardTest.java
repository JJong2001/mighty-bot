package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import mighty.game.Seat;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.View;
import mighty.game.trick.PublicPlay;
import mighty.game.trick.PublicTrick;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class DecisiveTrumpGuardTest {
  private static final String HAND = "S9 C5 C6 HQ C2";

  // 366판 3번 자리의 자기 패와 공개 이력. 대조군은 표시된 공개 카드만 변경한다.
  private View position(String hand, String opening, String second, String third) {
    List<PublicTrick> history = new ArrayList<>();
    for (String trick : List.of("1:" + opening + " 2:CQ 3:S4 4:S2 0:S7",
        "1:H8 2:" + second + " 3:H4 4:H2 0:H3", third,
        "1:HK 2:H5 3:H9 4:C7 0:C8", "1:S3 2:C3 3:S5 4:SK 0:S10")) {
      history.add(row(history.size() + 1, Trump.HEART, plays(trick).toArray(PublicPlay[]::new)));
    }
    return view(3, 1, Trump.HEART, 16, hand, "", new CardFriend(card(second)),
        new RevealedFriend(new Seat(2)), history, plays("4:DQ 0:D10 1:D3 2:D6"));
  }

  private static List<PublicPlay> plays(String text) {
    return Arrays.stream(text.split(" ")).map(token -> {
      String[] parts = token.split(":");
      return p(Integer.parseInt(parts[0]), parts[1]);
    }).toList();
  }

  private static final String THIRD = "2:H6 3:H7 4:HJ 0:C4 1:HA";

  private void assertChoice(View view, String expected) {
    var facts = new PlayFacts(view);
    assertEquals(card(expected), ScoreSupport.decisive(view, facts, facts.legalActions())
        .orElseThrow().card());
    assertEquals(card(expected), new RulePlayPolicy().choose(view).card());
  }

  @Test void game366SetsImmediatelyRatherThanPreservingThePointTrump() {
    assertChoice(position(HAND, "SA", "JK", THIRD), "HQ");
  }

  @Test void sideAceCanBeRuffed() {
    assertChoice(position(HAND.replace("HQ", "CA"), "SA", "JK", THIRD), "CA");
  }

  @Test void unseenMightyCanBeatTheQueen() {
    assertChoice(position(HAND, "SJ", "JK", THIRD), "HQ");
  }

  @Test void activeJokerCanBeatTheQueen() {
    assertChoice(position(HAND, "SA", "H10", THIRD), "HQ");
  }

  @Test void outstandingTrumpAceMakesThePointDecisiveNow() {
    assertChoice(position(HAND, "SA", "JK", "2:H6 3:H7 4:D4 0:C4 1:H10"), "HQ");
  }

  @Test void ninthTrickSecuresSetNowEvenAgainstAnInactiveLastTrickJoker() {
    var base = position(HAND, "SA", "H10", THIRD);
    var history = new ArrayList<>(base.context().history());
    for (String trick : List.of("4:DQ 0:D10 1:D3 2:D6 3:S9",
        "4:D2 0:D5 1:D8 2:DK 3:C2", "2:C9 3:C5 4:CA 0:C10 1:D9")) {
      history.add(row(history.size() + 1, Trump.HEART, plays(trick).toArray(PublicPlay[]::new)));
    }
    var view = view(3, 1, Trump.HEART, 13, "HQ C6", "", new CardFriend(card("H10")),
        new RevealedFriend(new Seat(2)), history, plays("4:SQ 0:S8 1:D4 2:D7"));
    assertChoice(view, "HQ");
  }
}
