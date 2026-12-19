package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import mighty.game.action.StandardPlay;
import mighty.game.observation.DeclarerInfo;
import mighty.game.observation.View;
import mighty.model.StandardCard;
import mighty.game.friend.CardFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class OpeningMightyAceReturnTest {

  @Test
  void preparedMightyFriendCallUsesTheGunOnlyAfterThePlannedAceWins() {
    var nt = Trump.NO_TRUMP;
    var first = row(1, nt, p(0, "HA"), p(1, "H2"), p(2, "H3"), p(3, "H4"), p(4, "H5"));
    var friend = new CardFriend(card("SA"));
    var policy = new RulePlayPolicy();
    var ace = (StandardCard) card("HA");
    var gun = (StandardCard) card("C3");
    for (var history : List.of(List.<mighty.game.trick.PublicTrick>of(), List.of(first))) {
      var raw = view(0, 0, nt, 17, "SK SQ SJ S10 S9 DA D2 HK C3" + (history.isEmpty() ? " HA" : ""),
          "C4 C5 C6", friend, UnrevealedFriend.INSTANCE, history, List.of());
      var info = (DeclarerInfo) raw.privateInfo();
      var prepared = new DeclarerInfo(info.hand(), info.discardedCards(), Optional.of(ace),
          Optional.of(gun));
      var v = new View(raw.self(), prepared, raw.role(), raw.contract(), friend, raw.context(),
          List.of());
      var expected = history.isEmpty() ? new StandardPlay(ace, false) : new StandardPlay(gun, true);
      assertEquals(expected, policy.chooseForContractTrial(v));
      assertEquals(expected, policy.choose(v));
    }
  }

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
    var opening = row(1, Trump.NO_TRUMP, p(0, "C5"), p(1, "SA"), p(2, "C7"), p(3, "C8"), p(4, "C9"));
    var next = view(1, 0, Trump.NO_TRUMP, 17, "D2 D4 D5 D6 D7 D8 D9 CA C6", "",
        v.friendSelection(), new mighty.game.friend.RevealedFriend(new mighty.game.Seat(1)),
        List.of(opening), List.of());
    assertEquals(card("CA"), policy.choose(next).card());
    assertEquals(card("CA"), policy.chooseForContractTrial(next).card());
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
