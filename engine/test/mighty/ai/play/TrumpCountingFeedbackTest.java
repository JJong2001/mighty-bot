package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import mighty.data.CardParser;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.model.Card;
import mighty.game.Seat;
import mighty.game.friend.SpecialFriend;
import mighty.game.friend.NoFriend;
import mighty.game.friend.RevealedFriend;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TrumpCountingFeedbackTest {

  private final RulePlayPolicy policy = new RulePlayPolicy();

  @ParameterizedTest
  @CsvSource({"S3 S5 SJ,SQ,S3", "S3 S5 S10,SJ,S3", "S8 S9 SQ,SK,S8", "S2 S4 SK,SA,S2"})
  void banksPointTrumpWhenTheOnlyUnseenTrumpOutranksIt(String own, String blocker, String low) {
    String buried = "D3 D4 D5";
    var trump = Trump.SPADE;
    var spades = new ArrayList<>(List.of("SA", "SK", "SQ", "SJ", "S10", "S9", "S8",
        "S7", "S6", "S5", "S4", "S3", "S2"));
    spades.removeAll(List.of(own.split(" ")));
    spades.remove(blocker);
    var history = List.of(
        row(1, trump, p(0, "DA"), p(1, "D2"), p(2, "D6"), p(3, "D7"), p(4, "D8")),
        row(2, trump, new mighty.game.trick.PublicPlay(new Seat(0), new mighty.game.action.JokerLead(Suit.SPADE)), p(1, spades.get(5)), p(2, spades.get(6)),
            p(3, spades.get(7)), p(4, spades.get(8))),
        row(3, trump, p(0, spades.get(0)), p(1, spades.get(1)), p(2, spades.get(2)),
            p(3, spades.get(3)), p(4, spades.get(4))),
        row(4, trump, p(0, "DK"), p(1, "D9"), p(2, "D10"), p(3, "DJ"), p(4, "DQ")),
        row(5, trump, p(0, "HQ"), p(1, "H2"), p(2, "H3"), p(3, "H6"), p(4, "H7")),
        row(6, trump, p(0, "CK"), p(1, "C6"), p(2, "C7"), p(3, "C8"), p(4, "C9")),
        row(7, trump, p(0, "C2"), p(1, "CA"), p(2, "C3"), p(3, "C4"), p(4, "C5")));
    var trick = List.of(p(1, "HA"), p(2, "HK"), p(3, "H4"), p(4, "H5"));
    List<List<Card>> hands = new ArrayList<>();
    for (int seat = 0; seat < 5; seat++) hands.add(new ArrayList<>());
    for (String holding : own.split(" ")) hands.get(0).add(card(holding));
    hands.get(1).add(card(blocker));
    history.forEach(t -> t.cards().forEach(play -> hands.get(play.seat().index()).add(play.action().card())));
    trick.forEach(play -> hands.get(play.seat().index()).add(play.action().card()));
    var remaining = new ArrayList<>(DeckFactory.create());
    for (String discard : buried.split(" ")) remaining.remove(card(discard));
    hands.forEach(remaining::removeAll);
    for (var hand : hands) {
      while (hand.size() < 10) hand.add(remaining.remove(0));
    }
    assertTrue(remaining.isEmpty());
    var bid = new Bid(16, trump);
    var v = replay(bid, bid, SpecialFriend.NONE,
        hands.stream().map(hand -> String.join(" ", hand.stream().map(Card::toCode).toList())).toList(),
        buried, history, trick);
    assertEquals(new Seat(0), v.self());
    assertTrue(new PlayFacts(v).winningActions().contains(p(0, low).action()));
    // All four actual tapes leave a higher ordinary trump outside and both specials spent.
    // Last seat can secure the point trump now rather than risk losing it to that superior card.
    var point = CardParser.parseList(own).stream().filter(c -> c.points() > 0).findFirst().orElseThrow();
    assertTrue(((StandardCard) card(blocker)).rank().value() > ((StandardCard) point).rank().value());
    assertTrue(new PlayFacts(v).winningActions().contains(p(0, point.toCode()).action()));
    assertEquals(point, policy.choose(v).card());
  }

  @ParameterizedTest
  @CsvSource({"S3 S5 SQ SK,SA", "S3 S5 S10 SJ,SQ"})
  void probesSingleBlockerWithCoverBeforePoints(String own, String blocker) {
    String buried = "D3 D4 D5";
    var h =
        countedHistory(
            Trump.SPADE,
            own,
            buried,
            "DA JK SA SK SQ SJ S10 S9 S8 S7 S6 S5 S4 S3 S2",
            blocker,
            List.of(),
            null);
    var v =
        view(
            0,
            0,
            Trump.SPADE,
            16,
            own,
            buried,
            SpecialFriend.NONE,
            NoFriend.INSTANCE,
            h,
            List.of());
    assertEquals(0, policy.choose(v).card().points());
    assertEquals(Suit.SPADE, ((StandardCard) policy.choose(v).card()).suit());
  }

  @ParameterizedTest
  @CsvSource({"SA SK SJ D2,S5 S9,SA", "SK SQ SJ D2,S5 S9,SK", "S9 S8 S7 D2,S5 S6,S9"})
  void oppositionDrawsAllInferiorTrumpsWhenOnlyDeclarerCanHoldThem(
      String own, String outside, String highest) {
    var last = row(6, Trump.SPADE, p(0, "S2"), p(1, "S10"), p(2, "H2"), p(3, "H3"), p(4, "H4"));
    var h =
        countedHistory(
            Trump.SPADE,
            own,
            "",
            "DA JK SA SK SQ SJ S10 S9 S8 S7 S6 S5 S4 S3 S2",
            outside,
            List.of(),
            last);
    var v =
        view(1, 0, Trump.SPADE, 16, own, "", SpecialFriend.NONE, NoFriend.INSTANCE, h, List.of());
    assertEquals(card(highest), policy.choose(v).card());
  }
}
