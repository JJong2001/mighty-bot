package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.friend.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class ObservedRouteTest {
  @Test
  void declarerDistributionSharesSlotsAndRespectsTheShownVoid() {
    var facts = new PlayFacts(view(0, 0, Trump.SPADE, 16,
        "S4 S7 S9 SQ DA H6 H7 HJ JK", "C4 C6 DK",
        SpecialFriend.FIRST_TRICK, new RevealedFriend(new Seat(1)),
        List.of(row(1, Trump.SPADE, p(0, "H5"), p(1, "SJ"), p(2, "H2"), p(3, "H3"), p(4, "H4"))),
        List.of(p(1, "C10"), p(2, "CJ"), p(3, "CQ"), p(4, "CA"))));
    var friend = new Seat(1);
    assertEquals(0, facts.locations().jointOwnership(Map.of(card("HA"), friend)).orElseThrow());
    var owners = facts.locations().sampleOpponents(new Random(37)).orElseThrow();
    assertEquals(32, owners.size());
    assertEquals(8, Collections.frequency(owners.values(), friend));
    assertNotEquals(friend, owners.get(card("HA")));
  }

  @Test
  void ruffTheReturnThenGiveTheFriendAnotherRuffOpportunity() {
    var trump = Trump.SPADE;
    var first = row(1, trump, p(0, "H5"), p(1, "SJ"), p(2, "H2"), p(3, "H3"), p(4, "H4"));
    var clubs = List.of(p(1, "C10"), p(2, "CJ"), p(3, "CQ"), p(4, "CA"));
    var turn = view(0, 0, trump, 16, "S4 S7 S9 SQ DA H6 H7 HJ JK", "C4 C6 DK",
        SpecialFriend.FIRST_TRICK, new RevealedFriend(new Seat(1)), List.of(first), clubs);
    var second = row(2, trump, clubs.get(0), clubs.get(1), clubs.get(2), clubs.get(3), p(0, "S4"));
    var lead = view(0, 0, trump, 16, "S7 S9 SQ DA H6 H7 HJ JK", "C4 C6 DK",
        SpecialFriend.FIRST_TRICK, new RevealedFriend(new Seat(1)), List.of(first, second), List.of());
    var policy = new RulePlayPolicy();
    for (var a : List.of(policy.choose(turn), policy.chooseForContractTrial(turn)))
      assertTrue(a.card() instanceof StandardCard c && c.suit() == Suit.SPADE && c.points() == 0,
          a.toString());
    for (var a : List.of(policy.choose(lead), policy.chooseForContractTrial(lead)))
      assertTrue(a.card() instanceof StandardCard c && c.suit() == Suit.HEART && c.points() == 0,
          a.toString());
  }

  @Test
  void lastOutsideTrumpBelongsToFriendAndCannotOverruff() {
    var t = Trump.SPADE;
    var history = List.of(
        row(1, t, p(0, "H5"), p(1, "SJ"), p(2, "H2"), p(3, "H3"), p(4, "H4")),
        row(2, t, p(1, "C10"), p(2, "CJ"), p(3, "CQ"), p(4, "CA"), p(0, "S4")),
        row(3, t, new mighty.game.trick.PublicPlay(new Seat(0),
            new mighty.game.action.JokerLead(Suit.SPADE)), p(1, "S2"), p(2, "SA"), p(3, "S3"), p(4, "S5")),
        row(4, t, p(0, "S9"), p(1, "SK"), p(2, "S10"), p(3, "D2"), p(4, "D3")),
        row(5, t, p(1, "S8"), p(2, "D4"), p(3, "D5"), p(4, "D6"), p(0, "S7")));
    var bid = new Bid(16, t);
    var hands = List.of("S4 S7 S9 SQ DA H5 H6 H7 HJ JK", "SJ C10 S2 SK S8 C3 S6 C2 C5 CK",
        "H2 CJ SA S10 D4 C7 D7 D8 H8 H9", "H3 CQ S3 D2 D5 C8 D9 D10 H10 HQ",
        "H4 CA S5 D3 D6 C9 DJ DQ HK HA");
    var v = replay(bid, bid, SpecialFriend.FIRST_TRICK, hands, "C4 C6 DK", history,
        List.of(p(1, "C3"), p(2, "C7"), p(3, "C8"), p(4, "C9")));
    var facts = new PlayFacts(v);
    assertTrue(facts.locations().guaranteedInHand(new Seat(1), card("S6")));
    assertFalse(facts.locations().guaranteedInHand(new Seat(2), card("S6")));
    var policy = new RulePlayPolicy();
    assertEquals(card("SQ"), policy.choose(v).card());
    assertEquals(card("SQ"), policy.chooseForContractTrial(v).card());
    var next = new ArrayList<>(history);
    next.add(row(6, t, p(1, "C3"), p(2, "C7"), p(3, "C8"), p(4, "C9"), p(0, "SQ")));
    var lead = replay(bid, bid, SpecialFriend.FIRST_TRICK, hands, "C4 C6 DK", next);
    for (var play : List.of(policy.choose(lead), policy.chooseForContractTrial(lead))) {
      assertTrue(play.card() instanceof StandardCard c && c.suit() == Suit.HEART
          && c.points() == 0, play::toString);
      var response = replay(bid, bid, SpecialFriend.FIRST_TRICK, hands, "C4 C6 DK", next,
          List.of(new mighty.game.trick.PublicPlay(new Seat(0), play)));
      assertEquals(new Seat(1), response.self());
      assertTrue(new PlayFacts(response).winningActions().stream()
          .anyMatch(a -> a.card().equals(card("S6"))));
    }
    var swapped = new ArrayList<>(hands);
    swapped.set(1, hands.get(1).replace("S6", "DK"));
    var spent = replay(bid, bid, SpecialFriend.FIRST_TRICK, swapped, "C4 C6 S6", next);
    var exhausted = new PlayFacts(spent);
    assertTrue(TrumpExchange.continueRuffs(spent, exhausted, exhausted.legalActions()).isEmpty());
  }

  @Test
  void noMightyOnEstablishedDeclarerRun() {
    var trump = Trump.DIAMOND;
    var history = List.of(
        row(1, trump, p(0, "HA"), p(1, "H2"), p(2, "H4"), p(3, "H5"), p(4, "H9")),
        row(2, trump, p(0, "DA"), p(1, "DQ"), p(2, "D3"), p(3, "D6"), p(4, "D8")),
        row(3, trump, p(0, "DK"), p(1, "DJ"), p(2, "D9"), p(3, "C2"), p(4, "H3")),
        row(4, trump, p(0, "D10"), p(1, "C7"), p(2, "S6"), p(3, "C5"), p(4, "H6")));
    var v = view(4, 0, trump, 18, "SA S4 C8 C9 H8 HK", "",
        new CardFriend(card("SA")), UnrevealedFriend.INSTANCE, history,
        List.of(p(0, "D2"), p(1, "C6"), p(2, "S5"), p(3, "S7")));
    var policy = new RulePlayPolicy();
    assertNotEquals(card("SA"), policy.choose(v).card());
    assertNotEquals(card("SA"), policy.chooseForContractTrial(v).card());
    var earlier = view(3, 0, trump, 18, "SA S4 C8 C9 H8 HK", "",
        new CardFriend(card("SA")), UnrevealedFriend.INSTANCE, history,
        List.of(p(0, "D2"), p(1, "C6"), p(2, "S5")));
    assertNotEquals(card("SA"), policy.choose(earlier).card());
    assertNotEquals(card("SA"), policy.chooseForContractTrial(earlier).card());
  }
}
