package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import mighty.game.action.Action;
import mighty.game.friend.CardFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.View;
import mighty.game.trick.PublicTrick;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

@org.junit.jupiter.api.parallel.ResourceLock(org.junit.jupiter.api.parallel.Resources.SYSTEM_PROPERTIES)
class NoTrumpJokerFriendTimingTest {
  private static final Trump NT = Trump.NO_TRUMP;

  @Test
  void actualPlayUsesDevelopmentTopAndThenInvitesJokerWithoutAForcedMove() {
    var probe = position(16, "H3 SA D2 D4 DK SJ", prefix());
    var next = new ArrayList<>(prefix());
    next.add(row(5,NT,p(0,"DK"),p(1,"DJ"),p(2,"H5"),p(3,"D6"),p(4,"CQ")));
    var offer = position(16, "H3 SA D2 D4 SJ", next);
    var policy = new RulePlayPolicy();
    var traces = new ArrayList<TurnTrace>();
    var key = NoTrumpJokerFriendTiming.EXPERIMENT;
    var old = System.getProperty(key);
    try {
      System.setProperty(key, "false");
      assertEquals(card("SJ"), policy.choose(probe).card());
      assertEquals(card("SJ"), policy.choose(offer).card());
      var trial = policy.chooseForContractTrial(probe);
      System.clearProperty(key);
      assertEquals(card("DK"), policy.choose(probe).card());
      assertEquals(card("D4"), policy.recommend(offer, traces::add).action().card());
      assertFalse(new PlayFacts(offer).isSuitTop(card("D4")));
      assertEquals(trial, policy.chooseForContractTrial(probe));
      assertTrue(traces.get(0).revisions().stream()
          .anyMatch(r -> r.stage().equals("declarer:joker-friend-timing")
              && r.before().card().equals(card("SJ")) && r.after().card().equals(card("D4"))));
    } finally {
      if (old == null) System.clearProperty(key);
      else System.setProperty(key, old);
    }
  }

  @Test
  void fullContractAndHandsWithoutRecaptureKeepTheOrdinaryPolicy() {
    var full = position(20, "H3 SA D2 D4 DK SJ", prefix());
    var noMighty = position(16, "H3 C5 D2 D4 DK SJ", prefix());
    assertNoChange(full);
    assertNoChange(noMighty);
  }

  @Test
  void spentJokerCannotBeAnInvitationAndASeparatePlanIsNotReplaced() {
    var history = new ArrayList<>(prefix());
    history.set(0, row(1,NT,p(0,"S3"),p(1,"JK"),p(2,"S9"),p(3,"S2"),p(4,"S10")));
    var spent = withPriorContract(
        view(0, 0, NT, 16, "H3 SA D2 D4 DK SJ", "C2 CK HK", new CardFriend(card("JK")),
            new mighty.game.friend.RevealedFriend(new mighty.game.Seat(1)), history, List.of()),
        new mighty.game.bidding.Bid(15, Trump.DIAMOND));
    assertNoChange(spent);
    var view = position(16, "H3 SA D2 D4 DK SJ", prefix());
    var facts = new PlayFacts(view);
    var existing = new PlayDecision(find(facts, "H3"), "other operating plan", true);
    assertSame(existing, NoTrumpJokerFriendTiming.prefer(view, facts, facts.legalActions(), existing));
  }

  @Test
  void ordinaryReturnIsIndependentOfDeclarersExperimentAndUsesOnlyTheFriendView() {
    var history = prefix().subList(0, 3);
    var raw = view(4, 0, NT, 16, "H2 H9 S4 CQ C5 JK S7", "",
        new CardFriend(card("JK")), UnrevealedFriend.INSTANCE, history, List.of());
    var friend = withPriorContract(raw, new mighty.game.bidding.Bid(15, Trump.DIAMOND));
    var policy = new RulePlayPolicy();
    var key = NoTrumpJokerFriendTiming.RETURN_EXPERIMENT;
    var old = System.getProperty(key);
    try {
      System.setProperty(key, "false");
      var trial = policy.chooseForContractTrial(friend);
      assertInstanceOf(mighty.game.action.JokerLead.class, policy.choose(friend));
      System.clearProperty(key);
      assertEquals(card("S4"), policy.choose(friend).card());
      assertEquals(trial, policy.chooseForContractTrial(friend));
    } finally {
      if (old == null) System.clearProperty(key);
      else System.setProperty(key, old);
    }
  }
  private static void assertNoChange(View view) {
    var facts = new PlayFacts(view);
    var baseline = new PlayDecision(find(facts, "SJ"), "ordinary winner", true);
    assertSame(baseline, NoTrumpJokerFriendTiming.prefer(view, facts, facts.legalActions(), baseline));
  }

  private static Action find(PlayFacts facts, String c) {
    return facts.legalActions().stream().filter(a -> a.card().equals(card(c)))
        .findFirst().orElseThrow();
  }

  private static View position(int points, String hand, List<PublicTrick> history) {
    var raw = view(0, 0, NT, points, hand, "C2 CK HK", new CardFriend(card("JK")),
        UnrevealedFriend.INSTANCE, history, List.of());
    return withPriorContract(raw, new mighty.game.bidding.Bid(15, Trump.DIAMOND));
  }

  private static List<PublicTrick> prefix() {
    return List.of(
        row(1,NT,p(0,"S3"),p(1,"S5"),p(2,"S9"),p(3,"S2"),p(4,"S10")),
        row(2,NT,p(4,"DQ"),p(0,"DA"),p(1,"D7"),p(2,"D8"),p(3,"D3")),
        row(3,NT,p(0,"S6"),p(1,"S8"),p(2,"D9"),p(3,"C4"),p(4,"SK")),
        row(4,NT,p(4,"S4"),p(0,"SQ"),p(1,"H4"),p(2,"C9"),p(3,"C6")));
  }
}
