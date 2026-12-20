package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import mighty.data.CardParser;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.observation.View;
import mighty.model.Card;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class SecuredFriendSideDiscardTest {
  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test
  void banksTheSideHonorRatherThanSpendingTheSingletonAceOnTheSameTrick() {
    for (boolean rotate : new boolean[] {false, true}) {
      var v = deal(rotate, false, false, true, false);
      var facts = new PlayFacts(v);
      assertTrue(facts.isAllyTrickSecured());
      assertFalse(facts.isSuitTop(card("SQ")));
      assertEquals(card("SQ"), policy.choose(v).card());
      assertEquals(card("SQ"), policy.chooseForContractTrial(v).card());
      var ace = play(0, "DA", rotate).action();
      assertEquals(card("SQ"),
          facts.resources().preservePointCover(new PlayDecision(ace, "side ace"), facts.legalActions())
              .action().card());
    }
  }

  @Test
  void keepsTheEstablishedSideWinner() {
    var v = deal(false, true, false, true, false);
    assertTrue(new PlayFacts(v).isSuitTop(card("SK")));
    assertNotEquals(card("SK"), policy.choose(v).card());
    assertNotEquals(card("SK"), policy.chooseForContractTrial(v).card());
  }

  @Test
  void doesNotBankTheHonorBeforeAPossibleOppositionJoker() {
    var v = deal(false, false, true, false, false);
    var f = new PlayFacts(v);
    assertFalse(f.isAllyTrickSecured());
    assertTrue(f.remainingSeats().stream().anyMatch(
        seat -> f.locations().mayPlay(seat, card("JK"), f.conditions())));
    assertTrue(f.resources().feedBlockedSidePoint(f.legalActions()).isEmpty());
    assertNotEquals(card("SQ"), policy.choose(v).card());
  }

  @Test
  void jokerBeingGoneDoesNotMakeAnOrdinaryAceSafeAgainstARuff() {
    var v = deal(false, false, true, true, true);
    var f = new PlayFacts(v);
    assertFalse(f.cards().outsideCards().contains(card("JK")));
    assertTrue(v.hand().contains(card("SA")));
    assertFalse(f.isAllyTrickSecured());
    assertTrue(f.remainingSeats().stream().anyMatch(
        seat -> f.locations().mayPlay(seat, card("CA"), f.conditions())));
    assertTrue(f.resources().feedBlockedSidePoint(f.legalActions()).isEmpty());
    assertNotEquals(card("SQ"), policy.choose(v).card());
  }

  private static View deal(boolean rotate, boolean promoted, boolean early,
      boolean discardJoker, boolean ownMighty) {
    String own = "SQ S8 S5 DA D2 CK C9 C7 C5 C3";
    String friend = "DK HA H2 H6 S2 C4 C8 D7 DJ H9";
    String firstOpponent = "D4 H3 SK S3 S4 D8 C2 C10 HK HQ";
    String secondOpponent = "D5 H4 SA S6 S7 D9 CJ HJ H10 JK";
    if (promoted) {
      own = own.replace("SQ", "SK");
      firstOpponent = firstOpponent.replace("SK", "SQ");
    }
    if (ownMighty) {
      own = own.replace("C3", "SA");
      secondOpponent = secondOpponent.replace("SA", "C3");
    }
    String buried = "D3 D10 CQ";
    var used = CardParser.parseList(own + " " + friend + " " + firstOpponent + " "
        + secondOpponent + " " + buried);
    var lastOpponent = String.join(" ", DeckFactory.create().stream()
        .filter(c -> !used.contains(c)).map(Card::toCode).toList());
    var hands = early ? List.of(own, firstOpponent, secondOpponent, lastOpponent, friend)
        : List.of(own, friend, firstOpponent, secondOpponent, lastOpponent);
    var trump = rotate ? Trump.HEART : Trump.CLUB;
    var start = new ArrayList<>(List.of(play(0, "D2", rotate)));
    var current = new ArrayList<mighty.game.trick.PublicPlay>();
    var secondLead = play(early ? 4 : 1, "HA", rotate);
    current.add(secondLead);
    String middle = discardJoker ? "JK" : "D5";
    var first = early ? List.of("D4", middle, "D6", "DK") : List.of("DK", "D4", middle, "D6");
    for (int i = 0; i < first.size(); i++) start.add(play(i + 1, first.get(i), rotate));
    if (!early) {
      current.add(play(2, "H3", rotate));
      current.add(play(3, "H4", rotate));
      current.add(play(4, "H5", rotate));
    }
    var opening = row(1, trump, start.toArray(mighty.game.trick.PublicPlay[]::new));
    var bid = new Bid(16, trump);
    return replay(bid, bid, new CardFriend(card("DK")),
        hands.stream().map(hand -> rotate(hand, rotate)).toList(), rotate(buried, rotate),
        List.of(opening), current);
  }

  private static mighty.game.trick.PublicPlay play(int seat, String code, boolean rotate) {
    return p(seat, rotate(code, rotate));
  }

  private static String rotate(String codes, boolean rotate) {
    return rotate ? codes.replace('C', '@').replace('H', 'C').replace('@', 'H') : codes;
  }
}
