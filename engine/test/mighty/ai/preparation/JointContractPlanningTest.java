package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.observation.DiscardView;
import mighty.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

class JointContractPlanningTest {
  private static final Seat SELF = new Seat(0);
  private static final Bid NT = new Bid(16,Trump.NO_TRUMP);
  private static final Bid CLUB = new Bid(18,Trump.CLUB);
  private static final Bid FULL = new Bid(20,Trump.NO_TRUMP);
  private static final List<Card> OWN = CardParser.parseList("SA SJ DA D8 HK H4 CQ CJ C10 C9 C8 C4 JK");
  private static final List<Card> MUD = CardParser.parseList("SJ D8 H4");
  private static final CardFriend ACE = new CardFriend(CardParser.parse("CA"));

  @Test void keepsCurrentAndSeparatesPublicReturnFromDirectFinal() {
    var stay = new PreparationPlan(NT,MUD,SpecialFriend.FIRST_TRICK,"base");
    var direct = new PreparationPlan(FULL,MUD,ACE,"ordinary");
    var announce = new PreparationPlan(FULL,MUD,ACE,"signalled",Optional.empty(),Optional.empty(),
        Optional.of(Suit.CLUB));
    var third = new PreparationPlan(CLUB,MUD,ACE,"suited");
    var list = new ArrayList<PreparationPlan>();
    list.add(stay);
    list.add(direct);
    for (int i=0;i<20;i++) list.add(new PreparationPlan(FULL,MUD,ACE,"duplicate"+i));
    list.add(announce);
    list.add(third);
    var representatives = JointContractPlanning.representatives(new DiscardView(SELF,NT,OWN),
        List.of(NT),list);
    assertEquals(stay, representatives.get(0));
    assertTrue(representatives.containsAll(List.of(direct,announce,third)));
    assertTrue(representatives.size()<=9);
    assertEquals(2, representatives.stream().filter(p -> p.contract().equals(FULL)).count());
  }

  @Test @ResourceLock(Resources.SYSTEM_PROPERTIES)
  void onlyAnEnabledD06ContributesItsOwnCandidate() {
    var stay = new PreparationPlan(NT,MUD,SpecialFriend.FIRST_TRICK,"base",
        Optional.of((StandardCard)CardParser.parse("C4")));
    var other = new PreparationPlan(CLUB,MUD,ACE,"other");
    var view = new DiscardView(SELF,NT,OWN);
    var key = FriendEntryPlanning.OPTION;
    var saved = System.getProperty(key);
    try {
      System.clearProperty(key);
      assertFalse(JointContractPlanning.representatives(view,List.of(NT),List.of(stay,other))
          .stream().anyMatch(p -> p.contract().equals(NT) && p.friend().equals(ACE)));
      System.setProperty(key,"true");
      assertTrue(JointContractPlanning.representatives(view,List.of(NT),List.of(stay,other))
          .stream().anyMatch(p -> p.contract().equals(NT) && p.friend().equals(ACE)));
    } finally {
      if(saved==null)System.clearProperty(key); else System.setProperty(key,saved);
    }
  }

  @Test void timeoutCannotUseUncompletedPairsOrCommitAnUpgrade() {
    var stay = new PreparationPlan(NT,MUD,SpecialFriend.FIRST_TRICK,"base");
    var upgrade = new PreparationPlan(CLUB,MUD,ACE,"suited");
    var clock = new AtomicLong();
    var evaluator = new PreparedRoundEvaluator(() -> clock.getAndAdd(3_000_000_000L));
    var result = evaluator.chooseJointDiscard(List.of(NT),OWN,List.of(stay,upgrade),
        List.of(stay,upgrade),List.of(),java.util.function.UnaryOperator.identity());
    assertFalse(result.joint());
    assertEquals(stay,result.plan());
  }

  @Test void exactSuitedSimulationDoesNotRedetermineTheNamedFriend() {
    var pool = new ArrayList<>(DeckFactory.create()); pool.removeAll(OWN);
    var round = PreparedRoundEvaluator.createRound(OWN.subList(0,10),NT,OWN.subList(10,13),pool);
    round.takeKitty(SELF);
    var plan = new PreparationPlan(CLUB,MUD,ACE,"scored operation").withExactFriend();
    var resolved = PreparedRoundEvaluator.resolvePreparation(round,plan);
    assertEquals(CLUB,round.contract());
    assertEquals(ACE,resolved.friend());
    assertEquals(ACE,round.friendSelection().orElseThrow());
    assertEquals(List.of(CLUB),resolved.beforeDiscard());
    assertTrue(resolved.afterDiscard().isEmpty());
  }
}