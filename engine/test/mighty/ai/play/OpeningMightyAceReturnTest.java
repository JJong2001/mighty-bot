package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.friend.CardFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class OpeningMightyAceReturnTest {

  @Test
  void sideAceSavesMightyInBothPolicies() {
    var v = view(1, 0, Trump.HEART, 17, "SA D2 D4 D5 D6 D7 D8 D9 CA C6", "",
        new CardFriend(card("SA")), UnrevealedFriend.INSTANCE, List.of(), List.of(p(0, "C10")));
    var policy = new RulePlayPolicy();
    assertEquals(card("CA"), policy.choose(v).card());
    assertEquals(card("CA"), policy.chooseForContractTrial(v).card());
  }

  @Test
  void noTrumpKeepsTheAceForTheNextRound() {
    var v = view(1, 0, Trump.NO_TRUMP, 17, "SA D2 D4 D5 D6 D7 D8 D9 CA C6", "",
        new CardFriend(card("SA")), UnrevealedFriend.INSTANCE, List.of(), List.of(p(0, "C5")));
    var policy = new RulePlayPolicy();
    assertEquals(card("SA"), policy.chooseForContractTrial(v).card());
    assertEquals(card("SA"), policy.choose(v).card());
  }

  private static final String HAND = "HA SA D3 D5 D9 DK C2 C8 S4 S7";

  @Test
  void playsTheOrdinaryAceAndReturnsTrumpEvenWithAnUnconfirmedRuffBehind() {
    var v = view(1, 0, Trump.DIAMOND, 17, HAND, "", new CardFriend(card("SA")),
        UnrevealedFriend.INSTANCE, List.of(), List.of(p(0, "H10")));
    var facts = new PlayFacts(v);
    var ace = p(1, "HA");
    assertFalse(facts.isSecured(ace));
    var candidates = HonorGamble.openingHonorCandidates(v, facts, facts.legalActions());
    assertTrue(candidates.contains(ace.action()));
    var policy = new RulePlayPolicy();
    assertEquals(card("HA"), policy.choose(v).card());

    var first = row(1, Trump.DIAMOND, p(0, "H10"), p(1, "HA"), p(2, "H2"), p(3, "H4"), p(4, "H7"));
    var next = view(1, 0, Trump.DIAMOND, 17, "SA D3 D5 D9 DK C2 C8 S4 S7", "",
        v.friendSelection(), UnrevealedFriend.INSTANCE, List.of(first), List.of());
    var returned = policy.recommend(next);
    assertTrue(returned.action().card() instanceof mighty.model.StandardCard card
        && Trump.DIAMOND.matches(card.suit()), returned.toString());
  }

  @Test
  void takesTheCertainOrdinaryAceWhenPlayingLast() {
    var v = view(4, 0, Trump.DIAMOND, 17, HAND, "", new CardFriend(card("SA")),
        UnrevealedFriend.INSTANCE, List.of(),
        List.of(p(0, "H10"), p(1, "H2"), p(2, "H4"), p(3, "H7")));
    assertEquals(card("HA"), new RulePlayPolicy().choose(v).card());
  }

  @Test
  void usesMightyWhenAnOpponentHasAlreadyRuffedTheAce() {
    var v = view(4, 0, Trump.DIAMOND, 17, HAND, "", new CardFriend(card("SA")),
        UnrevealedFriend.INSTANCE, List.of(),
        List.of(p(0, "H10"), p(1, "H2"), p(2, "H4"), p(3, "D7")));
    assertEquals(card("SA"), new RulePlayPolicy().choose(v).card());
  }
}
