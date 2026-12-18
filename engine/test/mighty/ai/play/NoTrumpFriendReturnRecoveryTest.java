package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.View;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class NoTrumpFriendReturnRecoveryTest {
  @Test void keepsJokerForTheBlockedClubRunOnTheActualFreshDeal() {
    var v = returnPosition("SA JK CK C9 C8 C6 C4 S5");
    var facts = new PlayFacts(v);
    assertEquals(card("SA"), NoTrumpFriendReturnRecovery.choose(v, facts, facts.legalActions())
        .orElseThrow().action().card());
    var policy = new RulePlayPolicy();
    assertEquals(card("SA"), policy.choose(v).card());
    assertEquals(card("SA"), policy.chooseForContractTrial(v).card());
  }

  @Test void cashesTheSecureMainWinnerWhileJokerIsStillAvailable() {
    var nt = Trump.NO_TRUMP;
    var observed = List.of(
        row(1, nt, p(0,"HA"), p(1,"H9"), p(2,"H6"), p(3,"H3"), p(4,"H5")),
        row(2, nt, p(0,"C2"), p(1,"CA"), p(2,"C5"), p(3,"CJ"), p(4,"D7")),
        row(3, nt, p(1,"H4"), p(2,"H7"), p(3,"H8"), p(4,"HQ"), p(0,"SA")));
    var v = view(0, 0, nt, 18, "JK CK C9 C8 C6 C4 S5", "D2 H10 S4", new CardFriend(card("CA")),
        new RevealedFriend(new Seat(1)), observed, List.of());
    var policy = new RulePlayPolicy();
    assertEquals(card("CK"), policy.choose(v).card());
    assertEquals(card("CK"), policy.chooseForContractTrial(v).card());
  }

  @Test void leavesExistingJokerChoiceWhenThereIsNoLongClubRunToDraw() {
    var v = returnPosition("SA JK CK C9 C4 S5 D4 D5");
    var facts = new PlayFacts(v);
    assertTrue(facts.winningActions().stream().anyMatch(a -> a.card().equals(card("JK"))
        && facts.isSecured(new mighty.game.trick.PublicPlay(v.self(), a))));
    assertTrue(NoTrumpFriendReturnRecovery.choose(v, facts, facts.legalActions()).isEmpty());
    assertEquals(card("JK"), new RulePlayPolicy().chooseForContractTrial(v).card());
  }

  @Test void keepsMightyWhenItAnchorsAnOrdinarySpadeRun() {
    var v = returnPosition("SA JK SK SQ S9 C9 C6 D4");
    var facts = new PlayFacts(v);
    assertTrue(facts.winningActions().stream().anyMatch(a -> a.card().equals(card("JK"))
        && facts.isSecured(new mighty.game.trick.PublicPlay(v.self(), a))));
    assertTrue(NoTrumpFriendReturnRecovery.choose(v, facts, facts.legalActions()).isEmpty());
    assertEquals(card("JK"), new RulePlayPolicy().chooseForContractTrial(v).card());
  }

  private static View returnPosition(String own) {
    var nt = Trump.NO_TRUMP;
    var first = row(1, nt, p(0,"HA"), p(1,"H9"), p(2,"H6"), p(3,"H3"), p(4,"H5"));
    var second = row(2, nt, p(0,"C2"), p(1,"CA"), p(2,"C5"), p(3,"CJ"), p(4,"D7"));
    return view(0, 0, nt, 18, own, "D2 H10 S4", new CardFriend(card("CA")),
        new RevealedFriend(new Seat(1)), List.of(first, second),
        List.of(p(1,"H4"), p(2,"H7"), p(3,"H8"), p(4,"HQ")));
  }
}
