package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.model.StandardCard;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class OppositionMightyTrumpPreservationTest {
  @Test
  void keepsAWinningTrumpAndItsLowCoverWhenDeclarerCashesMighty() {
    var v = afterDeclarerMighty("H3 HA C10 CJ CQ CK CA D10 DK");
    var decision = new RulePlayPolicy().recommend(v);
    assertTrue(decision.action().card() instanceof StandardCard card
        && !Trump.HEART.matches(card.suit()), decision.toString());
  }

  @Test
  void choosesAZeroPointSideDiscardUnderDeclarersMighty() {
    var v = afterDeclarerMighty("H3 HA C2 CJ CQ CK CA D10 DK");
    assertEquals(card("C2"), new RulePlayPolicy().choose(v).card());
  }

  @Test
  void keepsForcedTrumpDiscardsLegalWhenThereIsNoSideCard() {
    var v = afterDeclarerMighty("H3 H7 H8 H9 H10 HJ HQ HK HA");
    var action = new RulePlayPolicy().choose(v);
    assertTrue(new PlayFacts(v).legalActions().contains(action));
    assertTrue(action.card() instanceof StandardCard card && Trump.HEART.matches(card.suit()));
  }

  private static mighty.game.observation.View afterDeclarerMighty(String hand) {
    var history = List.of(
        row(1, Trump.HEART, p(0, "DA"), p(1, "D2"), p(2, "D3"), p(3, "D4"), p(4, "D5")));
    return view(
        4, 0, Trump.HEART, 16, hand, "", new CardFriend(card("D2")),
        new RevealedFriend(new Seat(1)), history,
        List.of(p(0, "SA"), p(1, "S2"), p(2, "S3"), p(3, "S4")));
  }
}
