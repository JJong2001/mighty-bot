package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import mighty.game.Seat;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.NonDeclarerInfo;
import mighty.game.observation.View;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class FriendIntentAssessmentTest {
  private static final String PROPERTY = "mighty.diagnostic.friendIntent";

  @Test
  void honorProbeAndDirectNamedCallAreDifferent() {
    var crown = view(1, 0, Trump.CLUB, 15, "DQ D8 H2 H3 C4 S10 D4 SA HK", "",
        new CardFriend(card("SA")), UnrevealedFriend.INSTANCE,
        List.of(row(1, Trump.CLUB, p(0,"HA"),p(1,"H8"),p(2,"HQ"),p(3,"H5"),p(4,"H4"))),
        List.of(p(0,"CK")));
    var f = assertChoice(crown, "C4", FriendIntentAssessment.Handoff.KEEP);
    assertTrue(f.hypotheses().contains(FriendIntentAssessment.Hypothesis.REMOVE_HIGHER));
    assertFalse(f.hypotheses().contains(FriendIntentAssessment.Hypothesis.SPEND_SPECIAL));
    var legal = new PlayFacts(crown).legalActions();
    var cover = legal.stream().filter(a -> a.card().equals(card("SA"))).findFirst().orElseThrow();
    assertEquals(FriendIntentAssessment.Comparison.CONFLICT,
        FriendIntentAssessment.compare(f, legal, cover));
    assertEquals(FriendIntentAssessment.Comparison.CANDIDATE_BLOCKED,
        FriendIntentAssessment.compare(f, List.of(cover), cover));

    var n = Trump.NO_TRUMP;
    var called = view(1, 0, n, 16, "H9 DK SQ HQ S3 S9 D4", "",
        new CardFriend(card("DK")), UnrevealedFriend.INSTANCE,
        List.of(
            row(1,n,p(0,"DA"),p(1,"D8"),p(2,"D2"),p(3,"D3"),p(4,"D6")),
            row(2,n,new mighty.game.trick.PublicPlay(new Seat(0),
                new mighty.game.action.StandardPlay((mighty.model.StandardCard) card("C3"),true)),
                p(1,"C8"),p(2,"JK"),p(3,"C6"),p(4,"C9")),
            row(3,n,p(4,"C2"),p(0,"SA"),p(1,"H10"),p(2,"CQ"),p(3,"D9"))),
        List.of(p(0,"D7")));
    var f2 = assertChoice(called, "DK", FriendIntentAssessment.Handoff.TAKE);
    assertTrue(f2.hypotheses().contains(FriendIntentAssessment.Hypothesis.NAMED_CALL));
    assertEquals(FriendIntentAssessment.Timing.NOT_LEADING, f2.tempo().timing());
  }

  @Test
  void knownAceLeadIsNotASpecialCall() {
    var n = Trump.NO_TRUMP;
    var v = view(3, 0, n, 16, "SA C4 S7 D7 S5", "",
        new CardFriend(card("SA")), UnrevealedFriend.INSTANCE,
        List.of(
          row(1,n,p(0,"SK"),p(1,"S8"),p(2,"S2"),p(3,"S10"),p(4,"S9")),
          row(2,n,p(0,"H7"),p(1,"H6"),p(2,"H10"),p(3,"HQ"),p(4,"H5")),
          row(3,n,p(3,"H8"),p(4,"HJ"),p(0,"HA"),p(1,"D6"),p(2,"H3")),
          row(4,n,p(0,"HK"),p(1,"C5"),p(2,"H2"),p(3,"D3"),p(4,"C6")),
          row(5,n,p(0,"H9"),p(1,"C9"),p(2,"H4"),p(3,"S4"),p(4,"C7"))),
        List.of(p(0,"CA"),p(1,"C2"),p(2,"C3")));
    var f = assertChoice(v, "C4", FriendIntentAssessment.Handoff.KEEP);
    assertFalse(f.hypotheses().contains(FriendIntentAssessment.Hypothesis.NAMED_CALL));
    assertTrue(f.tempo().keepsMighty());
  }

  @Test
  void leadFrameSeparatesTheAwardFromLaterReturnSignals() {
    var n = Trump.NO_TRUMP;
    var v = view(1, 0, n, 20, "HK H9 DK D9 SQ S9 S8 C6 C7", "",
        new CardFriend(card("CA")), new RevealedFriend(new Seat(1)),
        List.of(row(1,n,p(0,"C2"),p(1,"CA"),p(2,"C3"),p(3,"C4"),p(4,"C5"))),
        List.of());
    var c = v.context();
    var bids = List.of(new mighty.game.bidding.Bid(20,Trump.SPADE),
        new mighty.game.bidding.Bid(20,Trump.DIAMOND),
        new mighty.game.bidding.Bid(20,Trump.HEART), v.contract());
    var decorated = new View(v.self(),v.privateInfo(),v.role(),v.contract(),v.friendSelection(),
        new mighty.game.observation.Context(c.playOrder(),c.declarer(),c.friendStatus(),
          c.history(),bids,List.of(new mighty.game.bidding.PublicBid(c.declarer(),
              new mighty.game.bidding.BidOffer(bids.get(0))))),v.trick());
    var facts = new PlayFacts(decorated);
    var f = FriendIntentAssessment.inspect(decorated, facts, facts.legalActions());
    assertEquals(FriendIntentAssessment.Handoff.NOT_ON_THIS_TRICK, f.handoff());
    assertTrue(f.targets().stream().anyMatch(t -> t.suit()==mighty.model.Suit.SPADE
        && t.evidence().contains(FriendIntentAssessment.Source.AWARDED_FULL)));
    assertTrue(f.targets().stream().anyMatch(t -> t.suit()==mighty.model.Suit.HEART));
    assertTrue(f.supported().isEmpty());
    assertEquals(f, FriendIntentAssessment.inspect(decorated, new PlayFacts(decorated), facts.legalActions()));
  }

  @Test
  void independentHeartWinnerDoesNotResolveTheSpadeReturnTiming() {
    var n = Trump.NO_TRUMP;
    var v = PlayTestFixture.replay(new mighty.game.bidding.Bid(20, Trump.SPADE),
        new mighty.game.bidding.Bid(20, n), new CardFriend(card("CA")),
        List.of(
            "D8 C3 S3 S4 S5 S6 S7 S10 SJ SK",
            "D2 CA HA H9 DK D9 SQ S9 S8 C7",
            "JK C4 D5 D6 D7 D10 DJ DQ DA H2",
            "D3 C5 H3 H4 H5 H6 H7 H8 H10 HJ",
            "SA C2 HQ HK C8 C9 C10 CJ CQ CK"), "S2 D4 C6", List.of(
            row(1,n,p(0,"D8"),p(1,"D2"),p(2,"JK"),p(3,"D3"),p(4,"SA")),
            row(2,n,p(4,"C2"),p(0,"C3"),p(1,"CA"),p(2,"C4"),p(3,"C5"))));
    var facts = new PlayFacts(v);
    var frame = FriendIntentAssessment.inspect(v, facts, facts.legalActions());
    assertEquals(FriendIntentAssessment.Handoff.NOT_ON_THIS_TRICK, frame.handoff());
    assertTrue(frame.targets().stream().anyMatch(t -> t.suit() == mighty.model.Suit.SPADE
        && t.ordinaryReturnAvailable()));
    assertEquals(List.of(card("HA")), frame.tempo().independentWins().stream()
        .map(mighty.game.action.Action::card).toList());
    assertEquals(FriendIntentAssessment.Timing.CASH_OR_RETURN, frame.tempo().timing());
    assertTrue(frame.supported().isEmpty(), "A diagnostic must not bind the lead here");
  }

  private static FriendIntentAssessment.Frame assertChoice(
      View v, String expected, FriendIntentAssessment.Handoff handoff) {
    assertInstanceOf(NonDeclarerInfo.class, v.privateInfo());
    var policy = new RulePlayPolicy();
    var facts = new PlayFacts(v);
    var frame = FriendIntentAssessment.inspect(v, facts, facts.legalActions());
    assertEquals(handoff, frame.handoff());
    assertEquals(card(expected), policy.choose(v).card());
    assertEquals(card(expected), policy.chooseForContractTrial(v).card());
    var old = System.getProperty(PROPERTY);
    try {
      System.setProperty(PROPERTY,"true");
      var trace = new ArrayList<TurnTrace>();
      assertEquals(card(expected), policy.recommend(v,trace::add).action().card());
      var shadow = trace.get(0).revisions().stream()
          .filter(t -> t.stage().equals("friend-intent:shadow")).findFirst().orElseThrow();
      assertEquals(shadow.before(), shadow.after());
      assertTrue(shadow.reason().startsWith("AGREES"));
    } finally {
      if (old==null) System.clearProperty(PROPERTY);
      else System.setProperty(PROPERTY,old);
    }
    return frame;
  }
}
