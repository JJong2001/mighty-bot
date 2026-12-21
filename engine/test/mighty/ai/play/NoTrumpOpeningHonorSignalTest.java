package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.DeclarerInfo;
import mighty.game.observation.View;
import mighty.model.StandardCard;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class NoTrumpOpeningHonorSignalTest {
  private static final String DECLARER = NoTrumpOpeningHonorSignal.OPTION;
  private static final String FRIEND = "mighty.experimental.noTrumpJokerReturnSignal";
  private static final Trump NT = Trump.NO_TRUMP;

  @Test
  void bothPlayEntrypointsUseLowerOrdinaryTopForJokerAndDoNotAbandonPreparedEntry() {
    var named = new CardFriend(card("JK"));
    var opener = prepared(view(0, 0, NT, 17, "SA SK SQ DA DK DJ D10 D4 D2 C7",
        "CQ C5 C6", named, UnrevealedFriend.INSTANCE, List.of(), List.of()), "SK", "D2");
    var second = prepared(view(0, 0, NT, 17, "SA SK DA DK DJ D10 D4 D2 C7",
        "CQ C5 C6", named, UnrevealedFriend.INSTANCE,
        List.of(row(1, NT, p(0, "SQ"), p(1, "S3"), p(2, "S4"), p(3, "S5"), p(4, "S6"))),
        List.of()), "SK", "D2");
    var policy = new RulePlayPolicy();
    withFlags(false, false, () -> assertBoth(policy, opener, "SK"));
    withFlags(true, false, () -> {
      assertBoth(policy, opener, "SQ");
      assertBoth(policy, second, "D2");
    });
  }

  @Test
  void mightyFriendUsesTopButOutsideBlockerAndPreparedContinuationRemainIntact() {
    var policy = new RulePlayPolicy();
    var mighty = new CardFriend(card("SA"));
    var view = prepared(view(0, 0, NT, 17, "DA DK DQ D4 HA HK H7 CQ C7 JK",
        "C3 C5 C6", mighty, UnrevealedFriend.INSTANCE, List.of(), List.of()), "DQ", "D4");
    withFlags(true, false, () -> assertBoth(policy, view, "DA"));

    var joker = new CardFriend(card("JK"));
    var reserve = prepared(view(0, 0, NT, 17, "SA CA CK CQ H2 DA DK DQ D4 D2",
        "C3 C5 C6", joker, UnrevealedFriend.INSTANCE, List.of(), List.of()), "CA", "CQ");
    withFlags(true, false, () -> assertBoth(policy, reserve, "CK"));
    var blocked = prepared(view(0, 0, NT, 17, "SA CA CQ CJ H2 DA DK DQ D4 D2",
        "C3 C5 C6", joker, UnrevealedFriend.INSTANCE, List.of(), List.of()), "CA", "D2");
    withFlags(true, false, () -> assertBoth(policy, blocked, "CA"));
  }

  @Test
  void jokerFriendReturnsMainBeforeFallbackAndRejectsContradictedOpeningSignal() {
    var policy = new RulePlayPolicy();
    var confirmed = returnView("S8 S9 H3 H4 H5 C2 C3 D7", "S3");
    var fallback = returnView("S8 S9 H3 H4 H5 C2 C3 C4", "S3");
    var contradicted = returnView("S8 SK H3 H4 H5 C2 C3 C4", "S3");
    withFlags(false, true, () -> {
      assertBoth(policy, confirmed, "D7");
      assertBoth(policy, fallback, "S9");
      assertTrue(policy.recommend(fallback).reason().contains("차선"));
      assertFalse(policy.recommend(contradicted).reason().contains("차선"));
    });
  }

  @Test
  void aLaterActualCallCanUseTheStillLiveOpeningSignal() {
    var history = List.of(
        row(1, NT, p(0, "SQ"), p(1, "S3"), p(2, "S4"), p(3, "S5"), p(4, "S6")),
        row(2, NT, p(0, "DA"), p(1, "C8"), p(2, "D3"), p(3, "D5"), p(4, "D6")),
        row(3, NT, p(0, "D2"), p(1, "JK"), p(2, "D4"), p(3, "D7"), p(4, "D8")));
    var friend = withPriorContract(view(1, 0, NT, 17, "S8 S9 H3 H4 H5 C2 C3", "",
        new CardFriend(card("JK")), new RevealedFriend(new mighty.game.Seat(1)), history, List.of()),
        new Bid(16, Trump.DIAMOND));
    var policy = new RulePlayPolicy();
    withFlags(false, false, () -> assertFalse(policy.recommend(friend).reason().contains("차선")));
    withFlags(false, true, () -> {
      assertBoth(policy, friend, "S9");
      assertTrue(policy.recommend(friend).reason().contains("차선"));
    });
  }

  private static View returnView(String cards, String followedSpade) {
    var history = List.of(
        row(1, NT, p(0, "SQ"), p(1, followedSpade), p(2, "S4"), p(3, "S5"), p(4, "S6")),
        row(2, NT, p(0, "D2"), p(1, "JK"), p(2, "D3"), p(3, "D5"), p(4, "D6")));
    return withPriorContract(view(1, 0, NT, 17, cards, "",
        new CardFriend(card("JK")), new RevealedFriend(new mighty.game.Seat(1)), history, List.of()),
        new Bid(16, Trump.DIAMOND));
  }

  private static View prepared(View view, String first, String next) {
    var info = new DeclarerInfo(view.hand(), ((DeclarerInfo) view.privateInfo()).discardedCards(),
        java.util.Optional.of((StandardCard) card(first)),
        java.util.Optional.of((StandardCard) card(next)));
    return new View(view.self(), info, view.role(), view.contract(), view.friendSelection(),
        view.context(), view.trick());
  }

  private static void assertBoth(RulePlayPolicy policy, View view, String code) {
    var card = (StandardCard) card(code);
    assertEquals(new StandardPlay(card, false), policy.choose(view));
    assertEquals(new StandardPlay(card, false), policy.chooseForContractTrial(view));
  }

  private static void withFlags(boolean declarer, boolean friend, Runnable test) {
    var oldD = System.getProperty(DECLARER);
    var oldF = System.getProperty(FRIEND);
    try {
      System.setProperty(DECLARER, Boolean.toString(declarer));
      System.setProperty(FRIEND, Boolean.toString(friend));
      test.run();
    } finally {
      restore(DECLARER, oldD);
      restore(FRIEND, oldF);
    }
  }

  private static void restore(String key, String old) {
    if (old == null) System.clearProperty(key); else System.setProperty(key, old);
  }
}
