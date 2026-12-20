package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.Context;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class MightyReturnDevelopmentTest {
  private static final Trump NT = Trump.NO_TRUMP;
  private static final List<Bid> CONTRACTS =
      List.of(new Bid(16, NT), new Bid(20, Trump.CLUB), new Bid(20, NT));

  @Test
  void takesOnlyBrokenMainWithMightyWithoutSpendingClubAceOrJoker() {
    var v = position("SA DK DQ DJ CA CQ C9 C7 JK", "C6", "CK");
    var policy = new RulePlayPolicy();
    var wastedJoker = new PlayFacts(v).legalActions().stream()
        .filter(a -> a.card().equals(mighty.model.Joker.INSTANCE)).findFirst().orElseThrow();
    mighty.testing.PolicyOracleProbe.verify("DECL-01 spend Joker as if Mighty", policy.choose(v), wastedJoker,
        action -> assertEquals(card("SA"), action.card()));
    assertEquals(card("SA"), policy.chooseForContractTrial(v).card());
  }

  @Test
  void aPossibleJokerCallDoesNotVetoAnUnbrokenOwnLeadSequence() {
    var first = row(1, NT, p(0, "D8"), p(1, "D2"), p(2, "D3"), p(3, "DA"), p(4, "D4"));
    var base = view(0, 0, NT, 20, "SA DK DQ DJ CA CQ C9 C7 JK", "S8 SJ C4",
        new CardFriend(card("DA")), new RevealedFriend(new Seat(3)), List.of(first),
        List.of(p(3, "CJ"), p(4, "CK")));
    var v = publicSequence(base);
    assertTrue(new PlayFacts(v).cards().outsideCards().contains(card("C3")));
    var policy = new RulePlayPolicy();
    assertEquals(card("SA"), policy.choose(v).card());
    assertEquals(card("SA"), policy.chooseForContractTrial(v).card());
  }

  @Test
  void doesNotStealAnAlreadySecuredFriendClubKing() {
    var v = position("SA DK DQ DJ CA CQ C9 C7 JK", "CK", "C6");
    var facts = new PlayFacts(v);
    assertTrue(facts.isAllyTrickSecured());
    var policy = new RulePlayPolicy();
    var friend = facts.currentWinner().orElseThrow().seat();
    assertEquals(new Seat(1), friend);
    assertEquals(card("CK"), facts.currentWinner().orElseThrow().action().card());
    for (var action : List.of(policy.choose(v), policy.chooseForContractTrial(v))) {
      assertTrue(facts.legalActions().contains(action));
      var completed = new java.util.ArrayList<>(v.trick());
      completed.add(new PublicPlay(v.self(), action));
      assertEquals(friend, Rules.currentWinner(NT, v.trickNumber(), completed).orElseThrow().seat(),
          "The declarer must not cover the secured friend with any card, including ordinary A");
    }
  }

  @Test
  void savesMightyWhenMainIsReadyOrASideStillNeedsControl() {
    var ready = position("SA DK DQ DJ CA CK CQ CJ JK", "C6", "C2");
    var side = position("SA DQ DJ D6 CA CQ C9 C7 JK", "C6", "CK");
    var spadeAnchor = position("SA SQ S10 S6 CA CQ C9 C7 JK", "C6", "CK");
    var policy = new RulePlayPolicy();
    assertNotEquals(card("SA"), policy.chooseForContractTrial(ready).card());
    assertNotEquals(card("SA"), policy.chooseForContractTrial(side).card());
    assertNotEquals(card("SA"), policy.chooseForContractTrial(spadeAnchor).card());
  }

  @Test
  void aLowerSecuringCoverKeepsTheMasterLeadWithoutSpendingMighty() {
    var v = position("SA DK DQ CA CQ C9 C6 C7 JK", "C8", "C10");
    var policy = new RulePlayPolicy();
    assertEquals(card("CQ"), policy.choose(v).card());
    assertEquals(card("CQ"), policy.chooseForContractTrial(v).card());
  }

  @Test
  void evenASingleUnestablishedSideCardNeedsTheMightyEntry() {
    var first = row(1, NT, p(0, "HA"), p(1, "H4"), p(2, "H3"), p(3, "H7"), p(4, "H2"));
    var second = row(2, NT, p(0, "C2"), p(1, "CA"), p(2, "C10"), p(3, "C5"), p(4, "CJ"));
    var view = view(0, 0, NT, 18, "SA S5 CK C9 C8 C6 C4 JK", "S4 D2 H10",
        new CardFriend(card("CA")), new RevealedFriend(new Seat(1)), List.of(first, second),
        List.of(p(1, "C3"), p(2, "H9"), p(3, "C7"), p(4, "D3")));
    var policy = new RulePlayPolicy();
    // C7까지 나온 막자리에서는 C8로 이기고 CK와 마이티를 둘 다 보존한다.
    assertEquals(card("C8"), policy.choose(view).card());
    assertEquals(card("C8"), policy.chooseForContractTrial(view).card());
    var forced = view(0, 0, NT, 18, "SA S5 CK C9 C8 C6 C4 JK", "S4 D2 H10",
        new CardFriend(card("CA")), new RevealedFriend(new Seat(1)), List.of(first, second),
        List.of(p(1, "C3"), p(2, "H9"), p(3, "CQ"), p(4, "D3")));
    assertEquals(card("CK"), policy.choose(forced).card());
    assertEquals(card("CK"), policy.chooseForContractTrial(forced).card());
  }

  private static View position(String hand, String friendLead, String opponent) {
    var first = row(1, NT, p(0, "D8"), p(1, "DA"), p(2, "D2"), p(3, "D3"), p(4, "D4"));
    var base = view(0, 0, NT, 20, hand, "S8 SJ C4", new CardFriend(card("DA")),
        new RevealedFriend(new Seat(1)), List.of(first),
        List.of(p(1, friendLead), p(2, opponent), p(3, "C3"), p(4, "C5")));
    return publicSequence(base);
  }

  private static View publicSequence(View base) {
    var context = base.context();
    return new View(base.self(), base.privateInfo(), base.role(), base.contract(), base.friendSelection(),
        new Context(context.playOrder(), context.declarer(), context.friendStatus(), context.history(),
            CONTRACTS, context.auction()), base.trick());
  }
}
