package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class GeneralOrdinaryAttemptTest {
  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.CsvSource({"H,9", "H,J", "C,9", "D,J", "S,9"})
  void attemptUsesRelativeRankAndAlreadyActedHolders(String code, String rank) {
    var suit = Suit.parse(code.charAt(0));
    var r = Rank.parse(rank);
    var v = lastSeat(suit, r);
    var f = new PlayFacts(v);
    var action = HonorGamble.candidate(v, f, f.legalActions()).orElseThrow();
    assertEquals(new StandardCard(suit, r), action.card());
    var outlook = HonorGamble.outlook(v, f, action);
    assertTrue(outlook.upperAlreadyActed() > 0);
    assertEquals(0, outlook.upperBehind());
    assertEquals(action.card(), new RulePlayPolicy().choose(v).card());
  }

  @Test
  void absoluteFiftyPercentBaselineDoesNotVetoBetterMatchedResults() {
    assertTrue(HonorGamble.improvesHardContract(24, 16, 20, 25));
    assertFalse(HonorGamble.improvesHardContract(24, 16, 17, 25));
    assertFalse(HonorGamble.improvesHardContract(24, 16, 20, -5));
  }

  @Test
  void friendlyWinnerIsNotOvertakenForAnOrdinaryAttempt() {
    var base = lastSeat(Suit.HEART, Rank.NINE);
    var v =
        view(
            0,
            0,
            Trump.SPADE,
            16,
            base.hand().stream()
                .map(Card::toCode)
                .collect(java.util.stream.Collectors.joining(" ")),
            "C6 C7 C8",
            new CardFriend(card("H8")),
            new RevealedFriend(new Seat(1)),
            base.context().history(),
            base.trick());
    assertTrue(
        HonorGamble.candidate(v, new PlayFacts(v), new PlayFacts(v).legalActions()).isEmpty());
  }

  private static View lastSeat(Suit suit, Rank rank) {
    Suit off = suit == Suit.DIAMOND ? Suit.CLUB : Suit.DIAMOND;
    var plays = new ArrayList<PublicPlay>();
    plays.add(p(0, off.code() + "2"));
    plays.add(p(1, off.code() + "A"));
    plays.add(p(2, off.code() + "3"));
    plays.add(p(3, off.code() + "4"));
    plays.add(p(4, off.code() + "5"));
    int prev = rank.value() - 1;
    var current =
        List.of(
            p(1, suit.code() + String.valueOf(prev)),
            p(2, suit.code() + "3"),
            p(3, suit.code() + "4"),
            p(4, suit.code() + "5"));
    Set<Card> used = new HashSet<>();
    plays.forEach(p -> used.add(p.action().card()));
    current.forEach(p -> used.add(p.action().card()));
    var own = new ArrayList<Card>();
    own.add(new StandardCard(suit, rank));
    own.add(new StandardCard(suit, Rank.TWO));
    used.addAll(own);
    used.add(Rules.mighty(Trump.SPADE));
    used.add(Joker.INSTANCE);
    var rest =
        mighty.game.deal.DeckFactory.create().stream()
            .filter(c -> !used.contains(c) && c instanceof StandardCard st && st.suit() != suit)
            .toList();
    var buried = rest.subList(0, 3);
    own.addAll(rest.subList(3, 10));
    return view(
        0,
        0,
        Trump.SPADE,
        16,
        own.stream().map(Card::toCode).collect(java.util.stream.Collectors.joining(" ")),
        buried.stream().map(Card::toCode).collect(java.util.stream.Collectors.joining(" ")),
        new CardFriend(card(off.code() + "5")),
        new RevealedFriend(new Seat(4)),
        List.of(new PublicTrick(new TrickNumber(1), plays, new Seat(1))),
        current);
  }
}
