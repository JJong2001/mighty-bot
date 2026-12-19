package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.card;
import static mighty.ai.play.PlayTestFixture.row;
import static mighty.ai.play.PlayTestFixture.view;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.ArrayList;
import java.util.List;
import mighty.data.ActionConverter;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.model.Suit;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.trick.PublicPlay;
import mighty.game.trick.PublicTrick;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class OppositionLeadPressureTest {
  @Test
  void returnsTheDeclarersOpeningSuitAfterTakingTheTrumpLead() {
    var trump = Trump.SPADE;
    var position = view(2, 0, trump, 15, "H2 CA CK CQ D7 S2 S9 C3", "",
        new CardFriend(card("H4")), new RevealedFriend(new Seat(1)),
        history(trump, "0=HA 1=H4 2=H7 3=H5 4=D6", "0=S4 1=S6 2=SA 3=S7 4=S8"),
        List.of());
    assertEquals("H2", ActionConverter.encode(new RulePlayPolicy().choose(position)));
  }

  @Test
  void usesANonTopPointCardBeforeTheTopOrTheWaterCard() {
    var trump = Trump.SPADE;
    var position = view(2, 0, trump, 15, "H2 HK H10 CA CK S2 S9 C3", "",
        new CardFriend(card("H4")), new RevealedFriend(new Seat(1)),
        history(trump, "0=HA 1=H4 2=H7 3=H5 4=D6", "0=S4 1=S6 2=SA 3=S7 4=S8"),
        List.of());
    assertEquals("H10", ActionConverter.encode(new RulePlayPolicy().choose(position)));
  }

  @Test
  void keepsTheOtherAttackWhenAlliesHaveShownTheyAreOutOfTrump() {
    var trump = Trump.SPADE;
    var position = view(2, 0, trump, 15, "H2 CA CK CQ D7 S2 S9 C3", "",
        new CardFriend(card("H4")), new RevealedFriend(new Seat(1)),
        history(trump, "0=HA 1=H4 2=H7 3=H5 4=D6", "0=S4 1=S6 2=SA 3=D3 4=D4"),
        List.of());
    assertEquals("CA", ActionConverter.encode(new RulePlayPolicy().choose(position)));
  }

  @Test
  void repeatsTheOpeningSuitAfterAnotherOpponentsRuff() {
    var position = afterAllyRuffWithReturnLead(false);
    assertEquals("H10", ActionConverter.encode(new RulePlayPolicy().choose(position)));
  }

  @Test
  void doesNotOfferThePointCardWhenAnEnemyCanRuff() {
    var position = afterAllyRuffWithReturnLead(true);
    assertEquals("H3", ActionConverter.encode(new RulePlayPolicy().choose(position)));
  }

  private static mighty.game.observation.View afterAllyRuffWithReturnLead(boolean enemyVoid) {
    var trump = Trump.SPADE;
    var contract = new Bid(15, trump);
    var cards = enemyVoid ? List.of(
            "HA S4 H9 D9 H5 HJ HQ HK S5 S10",
            "H4 S6 C5 D4 SJ SQ SA D6 D7 D8",
            "H7 SK H2 D2 D10 DJ DQ DK C7 C8",
            "C2 S7 S9 D5 C9 C10 CJ CQ CK JK",
            "H6 S8 H8 DA H3 H10 CA C3 S2 C4") : List.of(
            "HA S4 H9 D9 H5 HQ HK S5 S10 SJ",
            "H4 S6 HJ D4 SQ SA D6 D7 D8 D10",
            "H7 SK H2 D2 DJ DQ DK C3 C4 C5",
            "C2 S7 S9 D5 C7 C8 C9 C10 CJ JK",
            "H6 S8 H8 DA H3 H10 CA CK CQ S2");
    var completed = history(trump,
        "0=HA 1=H4 2=H7 3=C2 4=H6", "0=S4 1=S6 2=SK 3=S7 4=S8",
        enemyVoid ? "2=H2 3=S9 4=H8 0=H9 1=C5" : "2=H2 3=S9 4=H8 0=H9 1=HJ",
        "3=D5 4=DA 0=D9 1=D4 2=D2");
    var v = PlayTestFixture.replay(contract, contract, new CardFriend(card("H4")),
        cards, "S3 D3 C6", completed);
    var facts = new PlayFacts(v);
    assertEquals(new Seat(4), v.self());
    assertEquals(new Seat(3), completed.get(2).winner());
    assertTrue(facts.cards().isVoid(new Seat(3), Suit.HEART));
    assertEquals(enemyVoid, facts.cards().isVoid(new Seat(1), Suit.HEART));
    if (enemyVoid) assertTrue(facts.locations().countRange(new Seat(1), Suit.SPADE).maximum() > 0);
    else assertFalse(facts.cards().isVoid(new Seat(0), Suit.HEART));
    assertTrue(facts.legalActions().stream().anyMatch(a -> a.card().equals(card("H3"))));
    assertTrue(facts.legalActions().stream().anyMatch(a -> a.card().equals(card("H10"))));
    return v;
  }

  private static final String[] SPADE_PRESSURE_HISTORY = {
    "0=D3 1=DQ 2=D6 3=D5 4=DA",
    "4=JK:S 0=SJ 1=S9 2=S5 3=S4",
    "4=SK 0=S2 1=C8 2=C4 3=S6",
    "4=S8 0=SA 1=C7 2=H2 3=S10",
    "0=C2 1=CQ 2=CA 3=C6 4=C9",
    "2=H3 3=HQ 4=H9 0=S3 1=H5"
  };

  @Test
  void keepsTheRuffLeadWhenThereIsNoComparablePointPressure() {
    var trump = Trump.SPADE;
    var position =
        view(
            4, 1, trump, 16, "C3 D7 D5 D2 S10", "",
            new CardFriend(card("DA")), new RevealedFriend(new Seat(3)),
            history(
                trump,
                "1=CQ 2=C10 3=CA 4=C5 0=S2",
                "0=H2 1=H8 2=HA 3=DA 4=H4",
                "3=SK 4=S6 0=JK 1=S5 2=SA",
                "0=D4 1=HJ 2=DK 3=D8 4=D10",
                "2=C2 3=C7 4=CK 0=DQ 1=C6"),
            List.of());
    assertEquals("C3", ActionConverter.encode(new RulePlayPolicy().choose(position)));
  }

  @Test
  void considersAnAvailablePointAttackEvenWithAnAlliedRuff() {
    var trump = Trump.HEART;
    var position =
        view(
            0, 1, trump, 15, "SK D4 C9 SQ", "",
            new CardFriend(card("JK")), new RevealedFriend(new Seat(2)),
            history(
                trump,
                "1=SA 2=S10 3=S5 4=S9 0=S3",
                "1=H4 2=JK 3=H5 4=H2 0=H7",
                "2=HJ 3=S8 4=H3 0=HA 1=H9",
                "0=C10 1=H10 2=CK 3=C5 4=C6",
                "1=HK 2=H6 3=C7 4=H8 0=C2",
                "1=D5 2=D3 3=D8 4=CJ 0=DJ"),
            List.of());
    assertEquals("SK", ActionConverter.encode(new RulePlayPolicy().choose(position)));
  }

  @Test
  void preservesTheOnlyPointAgainstTheDeclarersOperatingSuit() {
    var trump = Trump.SPADE;
    var completed = history(trump, SPADE_PRESSURE_HISTORY);
    completed.add(row(7, trump, plays("0=D4 1=D7 2=D8 3=HA 4=D2")));
    var position =
        view(
            2, 0, trump, 15, "DK H4 H6", "",
            new CardFriend(card("DA")), new RevealedFriend(new Seat(4)),
            completed,
            List.of());
    assertEquals("H4", ActionConverter.encode(new RulePlayPolicy().choose(position)));
  }

  @Test
  void favorsPresentPointPressureWhenTheLeadCanBeUsedSafelyAfterward() {
    var trump = Trump.SPADE;
    var position =
        view(
            1, 0, trump, 15, "HK D7 DJ H10", "",
            new CardFriend(card("DA")), new RevealedFriend(new Seat(4)),
            history(trump, SPADE_PRESSURE_HISTORY), List.of(plays("0=D4")));
    assertEquals("DJ", ActionConverter.encode(new RulePlayPolicy().choose(position)));
  }

  private static List<PublicTrick> history(Trump trump, String... turns) {
    var result = new ArrayList<PublicTrick>();
    for (String turn : turns) {
      result.add(row(result.size() + 1, trump, plays(turn)));
    }
    return result;
  }

  private static PublicPlay[] plays(String turn) {
    var result = new ArrayList<PublicPlay>();
    for (String token : turn.split(" ")) {
      var parts = token.split("=", 2);
      result.add(
          new PublicPlay(new Seat(Integer.parseInt(parts[0])), ActionConverter.decode(parts[1])));
    }
    return result.toArray(PublicPlay[]::new);
  }
}
