package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.DiscardView;
import mighty.game.round.ChipEvaluation;
import mighty.model.*;
import org.junit.jupiter.api.Test;

final class D17SideSingletonFullReturnTest {
  private static final Seat SELF = new Seat(0);
  private static final Bid AWARD = new Bid(17, Trump.HEART);
  private static final Bid FULL = new Bid(20, Trump.NO_TRUMP);

  private static List<DiscardPlanExplorer.Candidate> candidates(String hand, boolean quick) {
    var view = new DiscardView(SELF, AWARD, CardParser.parseList(hand));
    var explorer = new DiscardPlanExplorer();
    return quick ? explorer.sampledCandidates(view,AWARD) : explorer.explore(view,AWARD);
  }

  private static boolean sideEntry(PreparationPlan plan, Suit main, Suit side) {
    return plan.contract().equals(FULL) && plan.friend()==SpecialFriend.FIRST_TRICK
        && plan.publicReturn().filter(main::equals).isPresent()
        && plan.openingLead().filter(c->c.suit()==side).isPresent();
  }

  @Test void bothPreparationGeneratorsRetainASideWaterEntryWithoutDemandingSixMainCards() {
    for(boolean quick:List.of(false,true)){
      assertTrue(candidates("SA D5 CA CK HA HQ HJ H10 H2 JK D2 S2 C2",quick)
          .stream().anyMatch(c->sideEntry(c.plan(),Suit.HEART,Suit.DIAMOND)));
      assertTrue(candidates("SA H5 DA DK CA CQ CJ C10 C2 JK H2 S2 D2",quick)
          .stream().anyMatch(c->sideEntry(c.plan(),Suit.CLUB,Suit.HEART)));
    }
  }

  @Test void firstTrickSupportDoesNotEraseAnotherUnresolvedSideOrRequireRankSpecificCards() {
    var kept=CardParser.parseList("SA D5 CA CK HA HQ HJ H10 H2 JK");
    var lines=Arrays.stream(Suit.values()).map(s->DiscardLine.analyze(s,Trump.NO_TRUMP,kept,List.of())).toList();
    assertTrue(LongMainFullReturn.firstTrickTrial(AWARD,AWARD,FULL,List.of(),lines,
        lines.get(Suit.HEART.ordinal()),lines.get(Suit.DIAMOND.ordinal())).isPresent());
    var weak=CardParser.parseList("SA D5 C5 CK HA HQ HJ H10 H2 JK");
    var broken=Arrays.stream(Suit.values()).map(s->DiscardLine.analyze(s,Trump.NO_TRUMP,weak,List.of())).toList();
    assertTrue(LongMainFullReturn.firstTrickTrial(AWARD,AWARD,FULL,List.of(),broken,
        broken.get(Suit.HEART.ordinal()),broken.get(Suit.DIAMOND.ordinal())).isEmpty());
    assertFalse(candidates("SK D5 CA CK HA HQ HJ H10 H2 JK D2 S2 C2",false).stream()
        .anyMatch(c->c.plan().reason().equals(LongMainFullReturn.REASON)));
  }

  @Test void selectedPublicSignalAndExactFirstFriendSurviveRealPreparationResolution() {
    var hand=CardParser.parseList("SA D5 CA CK HA HQ HJ H10 H2 JK D2 S2 C2");
    var view=new DiscardView(SELF,AWARD,hand);
    var challenger=new DiscardPlanExplorer().explore(view,AWARD).stream()
        .map(DiscardPlanExplorer.Candidate::plan)
        .filter(p->sideEntry(p,Suit.HEART,Suit.DIAMOND)).findFirst().orElseThrow();
    var stay=new DiscardPlanExplorer().explore(view,AWARD).stream()
        .map(DiscardPlanExplorer.Candidate::plan)
        .filter(p->p.contract().equals(AWARD)&&p.friend()==SpecialFriend.NONE).findFirst().orElseThrow();
    // Research clock removes wall-time variability, not any risk check.
    var selected=PreparedRoundEvaluator.withResearchClock(()->0L)
        .chooseDiscard(List.of(AWARD),hand,List.of(stay,challenger),List.of());
    assertEquals(challenger,selected);
    // The broad screen has no completed deal, but a new bounded confirmation
    // can still price the candidate. Expiring both budgets must never approve it.
    var calls = new java.util.concurrent.atomic.AtomicInteger();
    var independent = PreparedRoundEvaluator.withResearchClock(
        () -> calls.getAndIncrement()==0 ? 0L : 2_000_000_001L);
    assertEquals(challenger,independent.chooseDiscard(List.of(AWARD),hand,List.of(stay,challenger),List.of()));
    var expired = new java.util.concurrent.atomic.AtomicLong();
    assertEquals(stay,PreparedRoundEvaluator.withResearchClock(()->expired.addAndGet(3_000_000_000L))
        .chooseDiscard(List.of(AWARD),hand,List.of(stay,challenger),List.of()));
    var pool=DeckFactory.create().stream().filter(c->!hand.contains(c)).toList();
    var r=PreparedRoundEvaluator.createRound(hand.subList(0,10),AWARD,hand.subList(10,13),pool);
    r.takeKitty(SELF);
    PreparedRoundEvaluator.resolvePreparation(r,selected);
    assertEquals(List.of(AWARD,new Bid(20,Trump.HEART),FULL),r.contractHistory());
    assertEquals(SpecialFriend.FIRST_TRICK,r.friendSelection().orElseThrow());
  }
}
