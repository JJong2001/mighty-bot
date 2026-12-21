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
import mighty.game.friend.CardFriend;
import mighty.game.observation.*;
import mighty.game.trick.PublicPlay;
import mighty.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

class FriendEntryPlanningTest {
  private static final Seat ME = new Seat(0);
  private static final Bid NT = new Bid(20, Trump.NO_TRUMP);
  private static final Bid CLUB = new Bid(20, Trump.CLUB);
  private static final List<Bid> HISTORY = List.of(CLUB, NT);
  private static final String BASE = "SA SJ DA D8 HK H4 CQ CJ C10 C9 C8 C4 JK";

  private static StandardCard card(String code) { return (StandardCard) CardParser.parse(code); }
  private static DiscardView view(String hand, Bid contract) {
    return new DiscardView(ME, contract, CardParser.parseList(hand), List.of());
  }
  private static PreparationPlan baseline(String burial, String target, String opening) {
    return new PreparationPlan(NT, CardParser.parseList(burial), new CardFriend(card(target)),
        "ordinary", Optional.of(card(opening)));
  }

  @Test void restoresLowEntryAndOffersBothTimingsWithoutRequiringAnOvertake() {
    var v = view(BASE, NT);
    var base = baseline("SJ D8 H4","HA","DA");
    var options = FriendEntryPlanning.candidates(v, HISTORY, base);
    var side = options.stream().filter(p -> p.friend().equals(new CardFriend(card("HA")))).toList();
    assertEquals(2,side.size());
    assertTrue(side.stream().allMatch(p -> Set.copyOf(p.discarded())
        .equals(Set.copyOf(CardParser.parseList("SJ D8 HK")))));
    assertTrue(side.stream().anyMatch(p -> p.openingLead().orElseThrow().equals(card("H4"))));
    assertTrue(side.stream().anyMatch(p -> p.openingLead().orElseThrow().equals(card("DA"))
        && p.secondLead().orElseThrow().equals(card("H4"))));
    assertTrue(options.stream().anyMatch(p -> p.friend().equals(new CardFriend(card("CA")))));
  }

  @Test void changesSuitWithoutNamingAVisibleOrUnavailableCard() {
    var v = view("SA SJ HA H8 DK D4 CQ CJ C10 C9 C8 C4 JK", NT);
    var base = baseline("SJ H8 D4","DA","HA");
    var options = FriendEntryPlanning.candidates(v, HISTORY, base);
    assertTrue(options.stream().anyMatch(p -> p.friend().equals(new CardFriend(card("DA")))
        && p.openingLead().orElseThrow().equals(card("D4"))));
    assertTrue(options.stream().noneMatch(p -> v.hand().contains(((CardFriend)p.friend()).card())));
    var voidInHearts = view(BASE.replace("HK H4","D9 SK"), NT);
    assertTrue(FriendEntryPlanning.candidates(voidInHearts, HISTORY, baseline("SJ D8 D9","HA","DA"))
        .stream().noneMatch(p -> p.friend().equals(new CardFriend(card("HA")))));
  }

  @Test void preparedEntryRunsViaOrdinaryPlayWhileFriendOnlySeesPublicInformation() {
    var v = view(BASE, NT);
    var options = FriendEntryPlanning.candidates(v, HISTORY, baseline("SJ D8 H4","HA","DA"));
    var plan = options.stream().filter(p -> p.openingLead().orElseThrow().equals(card("H4"))).findFirst().orElseThrow();
    var unseen = new ArrayList<>(DeckFactory.create());
    unseen.removeAll(v.hand());
    for (boolean trial : List.of(false,true)) {
      var round = PreparedRoundEvaluator.createRound(v.hand().subList(0,10), CLUB,
          v.hand().subList(10,13), unseen, List.of());
      round.takeKitty(ME);
      round.reviseContract(ME, NT);
      PreparedRoundEvaluator.applyPreparation(round, plan);
      var policy = new RulePlayPolicy();
      var first = trial ? policy.chooseForContractTrial(round.currentView()) : policy.choose(round.currentView());
      assertEquals(card("H4"),first.card());
      round.play(new PublicPlay(ME,first));
      assertFalse(round.currentView().privateInfo() instanceof DeclarerInfo);
    }
  }

  @Test @ResourceLock(Resources.SYSTEM_PROPERTIES)
  void offAndIncompletePairsKeepTheExistingPlan() {
    var v = view(BASE, NT);
    var base = baseline("SJ D8 H4","HA","DA");
    var nano = new AtomicLong();
    var planner = new PreparationPlanner(new PreparedRoundEvaluator(() -> nano.getAndAdd(3_000_000_000L)));
    var key = FriendEntryPlanning.OPTION;
    var prior = System.getProperty(key);
    try {
      System.clearProperty(key);
      assertSame(base, planner.withOptionalNoTrumpPlans(v,HISTORY,base,false));
      assertEquals(0,nano.get());
      System.setProperty(key,"true");
      assertSame(base, planner.withOptionalNoTrumpPlans(v,HISTORY,base,false));
      assertTrue(nano.get()>0);
    } finally {
      if (prior == null) System.clearProperty(key); else System.setProperty(key,prior);
    }
  }
}