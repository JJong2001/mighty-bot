package mighty.ai.preparation;

import static mighty.ai.preparation.S06Replay.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.data.CardParser;
import mighty.game.friend.*;
import mighty.game.observation.DiscardView;
import mighty.game.round.ChipEvaluation;
import mighty.model.Suit;

/** Standalone deterministic checks, intentionally outside the normal test suite. */
public final class P36Check {
  static final String PROOF = "mighty.experimental.preserveDenominationProof";
  static final String STAGE = "mighty.experimental.stagedFriendRecovery";

  public static void main(String[] args) {
    try (var ledger = ChipEvaluation.bind(table(CASH.get("equal"),0),ME)) {
      System.setProperty(NoTrumpFriendRecovery.OPTION,"true");
      var d=exact();
      var cards=new ArrayList<>(d.hands().get(ME));
      cards.addAll(d.kitty());
      var v=new DiscardView(ME,N16,cards,bids(true));
      for (int limit : new int[]{1,17,100}) {
        for (boolean stage : List.of(false,true)) {
          System.setProperty(STAGE, String.valueOf(stage));
          var clock = new AtomicInteger();
          var planner = new PreparationPlanner(PreparedRoundEvaluator.withResearchClock(
              () -> clock.incrementAndGet() > limit ? 3_000_000_000L : 0L));
          var plan = planner.chooseSampledConfirmed(v,List.of(N16));
          var expected = limit==100 || (limit==17 && stage)
              ? SpecialFriend.FIRST_TRICK : SpecialFriend.NONE;
          System.out.println(limit+" checks, staged="+stage+" "+plan.friend());
          if (plan.friend()!=expected) throw new AssertionError(plan);
        }
      }
      System.clearProperty(STAGE);
      System.clearProperty(NoTrumpFriendRecovery.OPTION);
      System.setProperty(NoTrumpNamedAceAlternatives.OPTION,"true");
      var loss="D2 DK C4 H2 HA C3 SA S9 D5 JK D10 CQ SK";
      var gain="S7 C9 CK SJ D5 DQ SQ SK SA DK D4 HA JK";
      System.setProperty(PROOF,"false");
      if (pick(loss).contract().points()!=18) throw new AssertionError("reference changed");
      System.setProperty(PROOF,"true");
      var corrected = pick(loss);
      var full = pick(gain);
      if (!corrected.contract().equals(N16) || !full.contract().equals(N20)
          || !full.publicReturn().equals(Optional.of(Suit.SPADE))
          || !full.friend().equals(new CardFriend(card("DA")))
          || !corrected.friend().equals(full.friend())) throw new AssertionError("unexpected plan");
    }
  }

  static PreparationPlan pick(String hand) {
    var v=new DiscardView(ME,N16,CardParser.parseList(hand),bids(true));
    var planner=new PreparationPlanner(PreparedRoundEvaluator.withResearchClock(()->0L));
    var choice=planner.chooseSampledConfirmed(v,List.of(N16));
    System.out.println(choice);
    return choice;
  }
}
