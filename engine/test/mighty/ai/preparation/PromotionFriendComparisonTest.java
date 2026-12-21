package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.DiscardView;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class PromotionFriendComparisonTest {
  private static final Bid BID = new Bid(16, Trump.HEART);
  private static final List<Card> BURIED = CardParser.parseList("S2 C2 D2");
  private static final List<Card> SEEN =
      CardParser.parseList("SA S8 HA HK H8 H4 D5 DK DQ C6 S2 C2 D2");

  private static PreparationPlan jokerPlan(String opening) {
    return new PreparationPlan(BID, BURIED,
        new CardFriend(Joker.INSTANCE), "", Optional.of((StandardCard) CardParser.parse(opening)));
  }

  @Test
  void changesOnlyFriendAndRecognizesTheTwoPromotableHonors() {
    var baseline = jokerPlan("D5");
    var option = PromotionFriendComparison.candidate(SEEN, baseline).orElseThrow();
    assertEquals(SpecialFriend.FIRST_TRICK, option.plan().friend());
    assertEquals(baseline.contract(), option.plan().contract());
    assertEquals(baseline.discarded(), option.plan().discarded());
    assertEquals(baseline.openingLead(), option.plan().openingLead());
    assertEquals(CardParser.parse("DA"), option.blocker());
    assertEquals(CardParser.parseList("DK DQ"), option.promoted());
  }

  @Test
  void doesNotUseLengthAsAnAutomaticFriendRule() {
    var three = CardParser.parseList("SA S8 HQ HJ H8 D5 DK DQ C6 C7 S2 C2 D2");
    var five = CardParser.parseList("SA HA HK H8 H4 H3 D5 DK DQ C6 S2 C2 D2");
    assertTrue(PromotionFriendComparison.candidate(three, jokerPlan("D5")).isPresent());
    assertTrue(PromotionFriendComparison.candidate(five, jokerPlan("D5")).isPresent());
    assertTrue(PromotionFriendComparison.candidate(five, jokerPlan("H3")).isEmpty());
  }

  @Test
  void doesNotCreditASecondOutsideBlockerOrAnAlreadyTopSide() {
    var twoBlockers = CardParser.parseList("SA S8 HA HK H8 H4 D5 DQ DJ C6 S2 C2 D2");
    var alreadyTop = CardParser.parseList("SA S8 HA HK H8 H4 D5 DA DK C6 S2 C2 D2");
    assertTrue(PromotionFriendComparison.candidate(twoBlockers, jokerPlan("D5")).isEmpty());
    assertTrue(PromotionFriendComparison.candidate(alreadyTop, jokerPlan("D5")).isEmpty());
  }

  @Test
  void requiresSettlementAndRouteGainsWithoutMoreSevereFailures() {
    var baseline = Collections.nCopies(4, new PromotionFriendComparison.Trial(0, false, false));
    assertTrue(PromotionFriendComparison.confirmed(baseline,
        Collections.nCopies(4, new PromotionFriendComparison.Trial(2, true, false)), 4));
    assertFalse(PromotionFriendComparison.confirmed(baseline,
        Collections.nCopies(4, new PromotionFriendComparison.Trial(2, false, false)), 4));
    assertFalse(PromotionFriendComparison.confirmed(baseline,
        Collections.nCopies(4, new PromotionFriendComparison.Trial(0, true, false)), 4));
    assertFalse(PromotionFriendComparison.confirmed(baseline,
        Collections.nCopies(4, new PromotionFriendComparison.Trial(2, true, true)), 4));
    var uncertain = List.of(new PromotionFriendComparison.Trial(8, true, false),
        new PromotionFriendComparison.Trial(-4, true, false),
        new PromotionFriendComparison.Trial(0, false, false),
        new PromotionFriendComparison.Trial(0, false, false));
    assertFalse(PromotionFriendComparison.confirmed(baseline, uncertain, 4));
    assertFalse(PromotionFriendComparison.confirmed(baseline, baseline, 5));
  }

  @Test
  @org.junit.jupiter.api.parallel.ResourceLock(org.junit.jupiter.api.parallel.Resources.SYSTEM_PROPERTIES)
  void leavesTheBaselineUnchangedWhenDisabledOrTimeIsExhausted() {
    var view = new DiscardView(new Seat(0), BID, SEEN);
    var baseline = jokerPlan("D5");
    var key = PromotionFriendComparison.FLAG;
    var previous = System.getProperty(key);
    try {
      System.setProperty(key, "false");
      assertSame(baseline, PromotionFriendComparison.refine(view, baseline));
    } finally {
      if (previous == null) System.clearProperty(key);
      else System.setProperty(key, previous);
    }
    var option = PromotionFriendComparison.candidate(SEEN, baseline).orElseThrow();
    assertFalse(PromotionFriendComparison.compare(view, baseline, option, 24, 0));
  }

  @Test
  void proposesBothLowOpeningPlansEvenWhenExistingPlanLeadsTheKing() {
    var baseline = jokerPlan("DK");
    var options = PromotionFriendComparison.alternatives(SEEN, baseline);
    assertEquals(2, options.size());
    assertEquals(List.of(new CardFriend(Joker.INSTANCE), SpecialFriend.FIRST_TRICK),
        options.stream().map(x -> x.plan().friend()).toList());
    assertTrue(options.stream().allMatch(x -> x.plan().openingLead().equals(
        Optional.of(CardParser.parse("D5"))) && x.plan().discarded().equals(BURIED)
        && x.plan().contract().equals(BID)));
  }

  @Test
  void confirmationUsesDifferentDealsAndComparesBothFriendsForTheSelectedOpening() {
    var unseen = mighty.game.deal.DeckFactory.create().stream().filter(x -> !SEEN.contains(x)).toList();
    var screen = PromotionFriendComparison.draws(unseen, "test", "screen", 10);
    var confirmation = PromotionFriendComparison.draws(unseen, "test", "confirm", 32);
    assertTrue(Collections.disjoint(screen, confirmation));
    assertEquals(screen, PromotionFriendComparison.draws(unseen, "test", "screen", 10));
    var view = new DiscardView(new Seat(0), BID, SEEN);
    var result = PromotionFriendComparison.study(view, jokerPlan("DK"), 4, 8,
        25_000_000_000L).orElseThrow();
    assertEquals(4, result.screened());
    assertEquals(8, result.confirmed());
    assertEquals(Optional.of(CardParser.parse("D5")), result.finalist().openingLead());
    // These accessors are constructor-guaranteed aggregates, not evidence of paired samples.
  }

  @Test
  void tracksEnemyJokerAndRequiresDeclarerToRecoverWithinTwoTricks() {
    var declarer = new Seat(0);
    var enemy = new Seat(1);
    var trumpByJoker = new mighty.game.trick.PublicTrick(new mighty.game.TrickNumber(2),
        List.of(play(0,"H4"), new mighty.game.trick.PublicPlay(enemy, new mighty.game.action.JokerFollow()),
            play(2,"H6"),play(3,"H7"),play(4,"H8")), enemy);
    var other = new mighty.game.trick.PublicTrick(new mighty.game.TrickNumber(3),
        List.of(play(1,"C4"),play(2,"C5"),play(3,"C6"),play(4,"C7"),play(0,"C8")), new Seat(4));
    var recovered = new mighty.game.trick.PublicTrick(new mighty.game.TrickNumber(4),
        List.of(play(4,"D4"),play(0,"DK"),play(1,"D6"),play(2,"D7"),play(3,"D8")), declarer);
    assertEquals(PromotionFriendComparison.Recovery.QUICK, PromotionFriendComparison.recovery(
        List.of(trumpByJoker,other,recovered), declarer, Optional.empty(), Trump.HEART));
    assertEquals(PromotionFriendComparison.Recovery.STALLED, PromotionFriendComparison.recovery(
        List.of(trumpByJoker,other,other,recovered), declarer, Optional.empty(), Trump.HEART));
    assertEquals(PromotionFriendComparison.Recovery.NO_INTERRUPTION, PromotionFriendComparison.recovery(
        List.of(trumpByJoker,other), declarer, Optional.of(enemy), Trump.HEART));
    var safe = Collections.nCopies(3, new PromotionFriendComparison.Trial(0, false, false));
    var stalled = Collections.nCopies(3, new PromotionFriendComparison.Trial(
        4, true, false, PromotionFriendComparison.Recovery.STALLED));
    assertFalse(PromotionFriendComparison.confirmed(safe, stalled, 3));
  }

  private static mighty.game.trick.PublicPlay play(int seat, String card) {
    return new mighty.game.trick.PublicPlay(new Seat(seat),
        new mighty.game.action.StandardPlay((StandardCard) CardParser.parse(card), false));
  }


  @Test
  void defaultsToLowJokerLeadEvenWithoutTheTrialFlag() {
    var view = new DiscardView(new Seat(0), BID, SEEN);
    var old = new PreparationPlan(BID, BURIED, SpecialFriend.FIRST_TRICK, "",
        Optional.of((StandardCard) CardParser.parse("DK")));
    var preferred = PromotionFriendComparison.refine(view, old, false);
    assertEquals(new CardFriend(Joker.INSTANCE), preferred.friend());
    assertEquals(Optional.of(CardParser.parse("D5")), preferred.openingLead());
    assertEquals(BID, preferred.contract());
    assertEquals(BURIED, preferred.discarded());
  }

  @Test
  void preservesAPlannedMightyButDoesNotTreatSideHonorsAsCertain() {
    var view = new DiscardView(new Seat(0), BID, SEEN);
    var mighty = jokerPlan("SA");
    assertSame(mighty, PromotionFriendComparison.preferLowOpening(view, mighty));
    assertTrue(PromotionFriendComparison.certainOpening(SEEN, BID.trump(),
        (StandardCard) CardParser.parse("SA")));
    assertFalse(PromotionFriendComparison.certainOpening(SEEN, BID.trump(),
        (StandardCard) CardParser.parse("DK")));
    var sideAce = CardParser.parseList("SA S8 HA HK H8 H4 D5 DA DK C6 S2 C2 D2");
    assertFalse(PromotionFriendComparison.certainOpening(sideAce, BID.trump(),
        (StandardCard) CardParser.parse("DA")));
  }

  @Test
  void canLeadLowWithoutPromotionAndDoesNotOverrideAHandHoldingJoker() {
    var weakSide = CardParser.parseList("SA S8 HA HK H8 H4 D5 DQ DJ C6 S2 C2 D2");
    var view = new DiscardView(new Seat(0), BID, weakSide);
    var low = PromotionFriendComparison.preferLowOpening(view, jokerPlan("DQ"));
    assertEquals(new CardFriend(Joker.INSTANCE), low.friend());
    assertEquals(Optional.of(CardParser.parse("D5")), low.openingLead());
    var withJoker = CardParser.parseList("SA JK HA HK H8 H4 D5 DK DQ C6 S2 C2 D2");
    var ownJoker = new DiscardView(new Seat(0), BID, withJoker);
    var baseline = new PreparationPlan(BID, BURIED, SpecialFriend.FIRST_TRICK, "",
        Optional.of((StandardCard) CardParser.parse("DK")));
    assertSame(baseline, PromotionFriendComparison.preferLowOpening(ownJoker, baseline));
  }

}
