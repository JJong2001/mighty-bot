package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.card;
import static mighty.ai.play.PlayTestFixture.p;
import static mighty.ai.play.PlayTestFixture.row;
import static mighty.ai.play.PlayTestFixture.view;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import mighty.ai.play.friend.FriendStrategy;
import mighty.data.ActionConverter;
import mighty.game.Seat;
import mighty.game.action.JokerLead;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicTrick;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class MightyFriendTrumpReturnTest {
  @Test
  void returnsTheOnlyOrdinaryTrumpAndKeepsJoker() {
    var trump = Trump.HEART;
    var friend = mightyFriend(2, 0, 15, trump, "C9 JK S2 H2 D5 D7 S4 D6", List.of(
        row(1, trump, p(0, "CA"), p(1, "C6"), p(2, "CQ"), p(3, "C2"), p(4, "C5")),
        row(2, trump, p(0, "H3"), p(1, "HQ"), p(2, "SA"), p(3, "S8"), p(4, "H4"))));

    assertEquals("H2", ActionConverter.encode(new RulePlayPolicy().choose(friend)));
  }

  @Test
  void retainsPointTrumpAndASideTopByWinningTheLeadWithJoker() {
    var trump = Trump.DIAMOND;
    var friend = mightyFriend(0, 3, 16, trump, "C7 CA DK S3 JK H9 C9 H2", List.of(
        row(1, trump, p(3, "HA"), p(4, "H6"), p(0, "H10"), p(1, "H5"), p(2, "H3")),
        row(2, trump, p(3, "D2"), p(4, "D9"), p(0, "SA"), p(1, "D3"), p(2, "D7"))));

    assertEquals("JK:D", ActionConverter.encode(new RulePlayPolicy().choose(friend)));
  }

  @Test
  void stillReturnsWithAJokerWhenThereIsNoOrdinaryTrump() {
    var trump = Trump.DIAMOND;
    var friend = mightyFriend(3, 4, 16, trump, "JK CJ S10 C5 CQ", List.of(
        row(1, trump, p(4, "H8"), p(0, "HQ"), p(1, "H3"), p(2, "H5"), p(3, "D7")),
        row(2, trump, p(3, "D9"), p(4, "D4"), p(0, "DQ"), p(1, "D6"), p(2, "D3")),
        row(3, trump, p(0, "HA"), p(1, "H4"), p(2, "H10"), p(3, "C2"), p(4, "H9")),
        row(4, trump, p(0, "H2"), p(1, "H7"), p(2, "HJ"), p(3, "S4"), p(4, "HK")),
        row(5, trump, p(4, "D5"), p(0, "DJ"), p(1, "DA"), p(2, "C10"), p(3, "SA"))));

    assertEquals("JK:D", ActionConverter.encode(new RulePlayPolicy().choose(friend)));
  }

  @Test
  void protectsDeclarersLastTrumpBeforeChoosingTheReturnCard() {
    var trump = Trump.DIAMOND;
    var friend = mightyFriend(1, 0, 17, trump, "D8 H2 H3 C2 C8 JK", List.of(
        row(1, trump, p(0, "SK"), p(1, "S4"), p(2, "S5"), p(3, "S6"), p(4, "D6")),
        row(2, trump, p(0, "DA"), p(1, "D7"), p(2, "D2"), p(3, "D3"), p(4, "D4")),
        row(3, trump, p(0, "DK"), p(1, "DQ"), p(2, "D5"), p(3, "D9"), p(4, "C4")),
        row(4, trump, p(0, "DJ"), p(1, "SA"), p(2, "C5"), p(3, "C6"), p(4, "C7"))));
    var facts = new PlayFacts(friend);
    var jokerTrump = new JokerLead(Suit.DIAMOND);
    assertEquals(List.of(card("D10")), facts.cards().trumps().outside());
    assertTrue(facts.legalActions().contains(jokerTrump));
    assertFalse(FriendStrategy.leadCandidates(friend, facts, facts.legalActions()).contains(jokerTrump));

    var chosen = new RulePlayPolicy().choose(friend);
    assertFalse(trump.matches(Rules.conditionsFor(trump, friend.trickNumber(), chosen).leadSuit()));
  }

  private static View mightyFriend(int seat, int declarer, int bid, Trump trump, String hand,
      List<PublicTrick> history) {
    return view(seat, declarer, trump, bid, hand, "", new CardFriend(Rules.mighty(trump)),
        new RevealedFriend(new Seat(seat)), history, List.of());
  }
}
