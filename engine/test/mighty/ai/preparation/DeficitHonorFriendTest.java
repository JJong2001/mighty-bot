package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.play.RulePlayPolicy;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.observation.DiscardView;
import mighty.game.observation.DeclarerInfo;
import mighty.game.trick.PublicPlay;
import mighty.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

class DeficitHonorFriendTest {
  private static final Seat ME = new Seat(0), OTHER = new Seat(1);
  private static final Bid NT = new Bid(16, Trump.NO_TRUMP);
  private static final String L5 = "SA SK S9 HA HQ H4 CA C9 C4 JK CQ D6 H5";
  private static final String L2 = "SA SK S9 HA HQ H4 CA C9 C4 JK DQ HJ H8";
  private static StandardCard card(String s) { return (StandardCard) CardParser.parse(s); }

  private static DiscardView view(String cards, Bid contract, Trump rival) {
    var auction = List.of(new PublicBid(ME,new BidOffer(new Bid(15,Trump.NO_TRUMP))),
        new PublicBid(OTHER,new BidOffer(new Bid(16,rival))));
    return new DiscardView(ME,contract,CardParser.parseList(cards),auction);
  }

  private static PreparationPlan baseline(Bid bid, String buried) {
    return new PreparationPlan(bid,CardParser.parseList(buried),SpecialFriend.FIRST_TRICK,
        "existing",Optional.of(card("CA")));
  }

  @Test @ResourceLock(Resources.SYSTEM_PROPERTIES)
  void retainedEntryCanBeatProposalButCannotUndoADeclaration() {
    var seventeen = new Bid(17,Trump.NO_TRUMP);
    var v = view(L5,NT,Trump.HEART);
    var evaluator = PreparedRoundEvaluator.withResearchClock(() -> 0L);
    var planner = new PreparationPlanner(evaluator);
    var proposed = new PreparationPlan(seventeen,CardParser.parseList("C4 CQ D6"),
        SpecialFriend.FIRST_TRICK,"FIRST_TRICK",Optional.of(card("H4")),Optional.empty());
    var selected=planner.withOptionalNoTrumpPlans(v,List.of(NT),proposed,false);
    assertEquals(NT,selected.contract());
    assertEquals(new CardFriend(card("HK")),selected.friend());
    assertEquals(selected,planner.withOptionalNoTrumpPlans(v,List.of(NT),proposed,true));
    assertSame(proposed,evaluator.compareRetainedHonor(List.of(NT,seventeen),
        v.hand(),v.auction(),proposed,selected,false));
    assertSame(selected,planner.withOptionalNoTrumpPlans(v,List.of(NT),selected,false));
  }

  @Test void l5OffersTheHeartGapIndependentlyOfTheRivalSuit() {
    var base = baseline(NT,"D6 H4 C4");
    var first = DeficitHonorFriend.candidates(view(L5,NT,Trump.HEART),base);
    assertEquals(first,DeficitHonorFriend.candidates(view(L5,NT,Trump.DIAMOND),base));
    var plan = first.get(0);
    assertEquals(new CardFriend(card("HK")),plan.friend());
    assertEquals(Set.copyOf(CardParser.parseList("D6 CQ C4")),Set.copyOf(plan.discarded()));
    assertEquals(card("CA"),plan.openingLead().orElseThrow());
    assertEquals(card("H4"),plan.secondLead().orElseThrow());
    assertTrue(plan.exactFriend());
  }

  @Test void l2IsAdmittedAtCurrentSixteenAndPreviouslyApprovedSeventeenButNotForcedHigher() {
    var seventeen = new Bid(17,Trump.NO_TRUMP);
    var options = DeficitHonorFriend.candidates(view(L2,NT,Trump.HEART),baseline(seventeen,"DQ C9 C4"));
    assertEquals(Set.of(NT,seventeen),Set.copyOf(options.stream().map(PreparationPlan::contract).toList()));
    assertTrue(options.stream().allMatch(p -> p.friend().equals(new CardFriend(card("HK")))
        && p.discarded().contains(card("DQ")) && p.secondLead().orElseThrow().equals(card("H4"))),options.toString());
    var full = new Bid(20,Trump.NO_TRUMP);
    assertTrue(DeficitHonorFriend.candidates(view(L2,NT,Trump.HEART),baseline(full,"DQ C9 C4"))
        .stream().noneMatch(p -> p.contract().equals(full)));
    assertTrue(DeficitHonorFriend.candidates(view(L2,full,Trump.HEART),baseline(full,"DQ C9 C4"))
        .stream().anyMatch(p -> p.contract().equals(full) && p.friend().equals(new CardFriend(card("HK")))));
  }

  @Test void refusesUnsupportedControlAndDoesNotCallItsOwnHonor() {
    var base = baseline(NT,"D6 H4 C4");
    assertTrue(DeficitHonorFriend.candidates(view(L5.replace("JK","D2"),NT,Trump.HEART),base).isEmpty());
    var noGap = DeficitHonorFriend.candidates(view(L5.replace("HQ","HK"),NT,Trump.HEART),base);
    assertTrue(noGap.stream().noneMatch(p -> p.friend().equals(new CardFriend(card("HK")))));
    assertTrue(DeficitHonorFriend.candidates(view(L5,new Bid(16,Trump.HEART),Trump.HEART),base).isEmpty());
  }

  @Test void plannedEntryExecutesInLiveAndTrialWithoutExposingPrivatePlan() {
    var v = view(L5,NT,Trump.HEART);
    var plan = DeficitHonorFriend.candidates(v,baseline(NT,"D6 H4 C4")).get(0);
    var unseen = new ArrayList<>(DeckFactory.create());
    unseen.removeAll(v.hand());
    for (boolean quick : List.of(false,true)) {
      var round = PreparedRoundEvaluator.createRound(v.hand().subList(0,10),NT,v.hand().subList(10,13),unseen,v.auction());
      round.takeKitty(ME);
      PreparedRoundEvaluator.applyPreparation(round,plan);
      var policy = new RulePlayPolicy();
      var play = quick ? policy.chooseForContractTrial(round.currentView()) : policy.choose(round.currentView());
      assertEquals(card("CA"),play.card());
      round.play(new PublicPlay(ME,play));
      assertFalse(round.currentView().privateInfo() instanceof DeclarerInfo);
      var service = mighty.application.round.RoundService.strategic();
      for (int i=0;i<4;i++) service.advance(round);
      assertEquals(ME,round.currentView().self());
      var second = quick ? policy.chooseForContractTrial(round.currentView()) : policy.choose(round.currentView());
      assertEquals(card("H4"),second.card());
    }
  }

  @Test @ResourceLock(Resources.SYSTEM_PROPERTIES)
  void offAndTimedOutUseIdenticalExistingPlan() {
    var v = view(L5,NT,Trump.HEART);
    var base = baseline(NT,"D6 H4 C4");
    var nano = new AtomicLong();
    var planner = new PreparationPlanner(new PreparedRoundEvaluator(() -> nano.getAndAdd(3_000_000_000L)));
    var key = DeficitHonorFriend.OPTION;
    var prior = System.getProperty(key);
    var paired = mighty.ai.PersonalStrategyDefaults.D13_R;
    var saved = System.getProperty(paired);
    try {
      System.clearProperty(key);
      System.setProperty(paired,"false");
      assertSame(base,planner.withOptionalNoTrumpPlans(v,List.of(NT),base,false));
      assertEquals(0,nano.get());
      System.setProperty(paired,"true");
      assertSame(base,planner.withOptionalNoTrumpPlans(v,List.of(NT),base,false));
      assertTrue(nano.get()>0);
      nano.set(0);
      assertSame(base,planner.withOptionalNoTrumpPlans(v,List.of(NT),base,true));
      assertTrue(nano.get()>0);
      nano.set(0);
      System.setProperty(key,"true");
      assertSame(base,planner.withOptionalNoTrumpPlans(v,List.of(NT),base,false));
      assertTrue(nano.get()>0);
    } finally {
      if (saved == null) System.clearProperty(paired); else System.setProperty(paired,saved);
      if (prior == null) System.clearProperty(key); else System.setProperty(key,prior);
    }
  }
}
