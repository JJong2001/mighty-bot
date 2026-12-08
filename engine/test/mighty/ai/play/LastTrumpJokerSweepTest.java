package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import mighty.game.Seat;
import mighty.game.action.JokerLead;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.View;
import mighty.game.trick.PublicTrick;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class LastTrumpJokerSweepTest {
  @Test
  void ninthTrickNamesHeartsEvenThoughClubsIsTheOnlySuitHeld() {
    var position = ninthTrick("CA", "SK DK HQ");
    var facts = new PlayFacts(position);
    assertEquals(new JokerLead(Suit.CLUB),
        JokerExpiry.choose(position, facts, facts.legalActions()).orElseThrow().action());
    assertChoice(position, new JokerLead(Suit.HEART));
  }

  @Test
  void keepsUsualSuitWhenTheLastTrumpHasBeenPlayed() {
    assertChoice(ninthTrick("CA", "H2 DK HQ"), new JokerLead(Suit.CLUB));
  }

  @Test
  void keepsUsualSuitWhenTheRemainingClubIsNotTop() {
    assertChoice(ninthTrick("C5", "SK DK HQ"), new JokerLead(Suit.CLUB));
  }

  private static View ninthTrick(String clubPlayed, String buried) {
    return atLead("JK CQ", buried, List.of(
        "0 S7 S9 S6 S4 SQ", "4 H4 HK HA H7 C4", "1 D8 DA D9 D7 C7", "2 S10 S8 S2 S3 H8",
        "1 DQ D10 D6 C6 H6", "0 H5 H3 H9 SJ H10", "4 CJ C3 C10 " + clubPlayed + " SA",
        "3 D5 CK HJ DJ D4"));
  }

  @Test
  void eighthTrickNamesHeartsToCashBothClubTops() {
    var position = atLead("JK CQ CK", "D9 C3 S8", List.of(
        "0 C4 C7 CA SA CJ", "3 SJ S2 SQ S6 S7", "0 H3 H6 H4 HJ HQ", "4 S4 SK S9 S10 S3",
        "0 H10 C6 H7 HA HK", "3 DK DJ H9 D5 D10", "0 H8 C10 H5 DQ DA"));
    assertChoice(position, new JokerLead(Suit.HEART));
  }

  @Test
  void eighthTrickUsesAnOrdinaryWinningTrumpAndKeepsTheJoker() {
    var position = atLead("JK CQ HK", "DK S8 DJ", List.of(
        "0 DQ D5 D9 SA D10", "3 C3 C6 C10 CJ C7", "1 S3 SQ S10 S7 SJ", "2 H8 H3 S4 H9 H4",
        "0 HA HJ H10 CK S6", "0 H5 DA H6 C4 S9", "2 H7 CA S2 HQ SK"));
    assertChoice(position, p(0, "HK").action());
  }

  private static void assertChoice(View view, mighty.game.action.Action expected) {
    var policy = new RulePlayPolicy();
    assertEquals(expected, policy.choose(view));
    assertEquals(expected, policy.chooseForContractTrial(view));
  }

  private static View atLead(String hand, String buried, List<String> history) {
    List<PublicTrick> rows = IntStream.range(0, history.size()).mapToObj(index -> {
      var tokens = history.get(index).split(" ");
      int leader = Integer.parseInt(tokens[0]);
      var cards = Arrays.copyOfRange(tokens, 1, tokens.length);
      return row(index + 1, Trump.HEART, IntStream.range(0, cards.length)
          .mapToObj(offset -> p((leader + offset) % 5, cards[offset]))
          .toArray(mighty.game.trick.PublicPlay[]::new));
    }).toList();
    return view(0, 0, Trump.HEART, 15, hand, buried, new CardFriend(card("SA")),
        new RevealedFriend(new Seat(3)), rows, List.of());
  }
}
