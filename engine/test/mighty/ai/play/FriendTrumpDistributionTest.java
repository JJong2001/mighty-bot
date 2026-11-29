package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.ai.play.friend.FriendStrategy;
import mighty.game.Seat;
import mighty.game.action.JokerLead;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.View;
import mighty.game.trick.PublicTrick;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class FriendTrumpDistributionTest {
  private static final Trump TRUMP = Trump.DIAMOND;

  @Test
  void unnecessaryKingUnderOppositionAceSuggestsExhaustion() {
    var facts = new PlayFacts(withKing("DK", "D3", "S7"));
    assertEquals(java.util.Set.of(new Seat(4)), facts.cards().trumps().likelyDepletedOpponents(facts));
  }

  @Test
  void finalSeatKingIsNotDepletionEvidence() {
    var facts = new PlayFacts(withKing("D3", "DK", "S7"));
    assertTrue(facts.cards().trumps().likelyDepletedOpponents(facts).isEmpty());
  }

  @Test
  void laterOrdinaryTrumpRevokesDepletionEvidence() {
    var facts = new PlayFacts(withKing("DK", "D3", "D5"));
    assertTrue(facts.cards().trumps().likelyDepletedOpponents(facts).isEmpty());
  }

  @Test
  void keepsTrumpJokerWithoutOrdinaryTrumpWhenOppositionCanHoldTwo() {
    var original = withKing("DK", "D3", "S7");
    var v = friendOnLead("JK H2 H3 H4 H5 C8 C9", "SA", original.context().history());
    var facts = new PlayFacts(v);
    assertTrue(facts.cards().trumps().own().isEmpty());
    assertTrue(FriendStrategy.leadCandidates(v, facts, facts.legalActions())
        .contains(new JokerLead(Suit.DIAMOND)));
  }

  @Test
  void protectsDeclarersOnlyExternalTrumpEvenFromJokerLead() {
    var v = friendOnLead("D8 H2 H3 C2 C8 JK", "DQ", List.of(
        row(1, TRUMP, p(0, "SA"), p(1, "S4"), p(2, "S5"), p(3, "S6"), p(4, "S7")),
        row(2, TRUMP, p(0, "DA"), p(1, "D7"), p(2, "D2"), p(3, "D3"), p(4, "D4")),
        row(3, TRUMP, p(0, "DK"), p(1, "D6"), p(2, "D5"), p(3, "D9"), p(4, "C4")),
        row(4, TRUMP, p(0, "DJ"), p(1, "DQ"), p(2, "C5"), p(3, "C6"), p(4, "C7"))));
    var facts = new PlayFacts(v);
    assertEquals(List.of(card("D10")), facts.cards().trumps().outside());
    assertTrue(facts.legalActions().contains(new JokerLead(Suit.DIAMOND)));
    var candidates = FriendStrategy.leadCandidates(v, facts, facts.legalActions());
    assertFalse(candidates.contains(new JokerLead(Suit.DIAMOND)));
    assertTrue(candidates.stream().noneMatch(a -> a.card().equals(card("D8"))));
    assertTrue(candidates.contains(new RulePlayPolicy().choose(v)));
  }

  @Test
  void captureWithKingDoesNotCountAsDepletion() {
    var v = friendOnLead("D8 H2 H3 H4 H5 C8 C9", "SA", List.of(
        row(1, TRUMP, p(0, "CK"), p(1, "C5"), p(2, "C2"), p(3, "CA"), p(4, "C3")),
        row(2, TRUMP, p(3, "D4"), p(4, "DK"), p(0, "D2"), p(1, "D7"), p(2, "D3")),
        row(3, TRUMP, p(4, "S7"), p(0, "S8"), p(1, "SA"), p(2, "S9"), p(3, "S6"))));
    var facts = new PlayFacts(v);
    assertTrue(facts.cards().trumps().likelyDepletedOpponents(facts).isEmpty());
  }

  @Test
  void returnsAfterThreeRoundsIfAnOpponentCanStillHoldTwo() {
    var v = friendOnLead("D8 H2 H3 H4 H5 C9", "DQ", List.of(
        row(1, TRUMP, p(0, "SK"), p(1, "S4"), p(2, "S5"), p(3, "S6"), p(4, "S7")),
        row(2, TRUMP, p(0, "DK"), p(1, "D6"), p(2, "D2"), p(3, "C3"), p(4, "C4")),
        row(3, TRUMP, p(0, "DJ"), p(1, "D7"), p(2, "D3"), p(3, "C5"), p(4, "C6")),
        row(4, TRUMP, p(0, "D10"), p(1, "DQ"), p(2, "D4"), p(3, "C7"), p(4, "C8"))));
    var facts = new PlayFacts(v);
    assertEquals(3, facts.cards().trumps().outside().size());
    assertEquals(card("D8"), new RulePlayPolicy().choose(v).card());
  }

  private static View withKing(String fourthSeatCard, String lastSeatCard, String laterCard) {
    return friendOnLead("D8 H2 H3 H4 H5 C8 C9", "SA", List.of(
        row(1, TRUMP, p(0, "CK"), p(1, "C5"), p(2, "C2"), p(3, "CA"), p(4, "C3")),
        row(2, TRUMP, p(3, "DA"), p(4, fourthSeatCard), p(0, "D2"), p(1, "D7"),
            p(2, lastSeatCard)),
        row(3, TRUMP, p(3, "S6"), p(4, laterCard), p(0, "S8"), p(1, "SA"), p(2, "S9"))));
  }

  private static View friendOnLead(String own, String designated, List<PublicTrick> history) {
    return view(1, 0, TRUMP, 17, own, "", new CardFriend(card(designated)),
        new RevealedFriend(new Seat(1)), history, List.of());
  }
}
