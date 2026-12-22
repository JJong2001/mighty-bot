package mighty.ai.planning;

import static mighty.ai.analysis.Combinations.choose;

import java.util.*;
import mighty.ai.analysis.HoldingControl;
import mighty.ai.bidding.BiddingHand;
import mighty.game.deal.DeckFactory;
import mighty.game.rule.Rules;
import mighty.model.*;

/**
 * 자기 패와 알려진 제거 카드로 자력 소진과 지원 뒤 선 복귀를 구분합니다.
 */
public record NoTrumpControlPlan(
    Suit primary,
    HoldingControl holding,
    double residualThreat,
    boolean runBeforeSupport,
    Set<Suit> returnEntries) {

  public NoTrumpControlPlan {
    returnEntries = Set.copyOf(returnEntries);
  }

  public static NoTrumpControlPlan analyze(List<Card> own, Collection<? extends Card> removed) {
    return analyze(own, removed, NoTrumpPlanner.signallingSuit(BiddingHand.from(own)));
  }

  public static NoTrumpControlPlan analyze(
      List<Card> own, Collection<? extends Card> removed, Suit primary) {
    var control = HoldingControl.analyze(own, List.copyOf(removed), Trump.NO_TRUMP, primary);
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    int rounds = control.topRun() + (own.contains(Joker.INSTANCE) ? 1 : 0);
    double residual = sweepResidual(own, removed, primary, rounds);
    Set<Suit> entries = new HashSet<>();
    boolean sideLoss = false;
    for (Suit suit : Suit.values()) {
      if (suit == primary) {
        continue;
      }
      var side = HoldingControl.analyze(own, List.copyOf(removed), Trump.NO_TRUMP, suit);
      if (side.topRun() > 0) {
        entries.add(suit);
      }
      sideLoss |= side.length() > side.topRun();
    }
    // 지원 한 번으로 사이드 패배 하나를 지우는 가치와 주력의 잔존 위협을 비교합니다.
    boolean run =
        primary != mighty.suit()
            && control.topRun() >= 2
            && own.contains(Joker.INSTANCE)
            && sideLoss
            && residual < 1;
    return new NoTrumpControlPlan(primary, control, residual, run, entries);
  }

  /** Remaining outside-suit exposure when Joker is reserved for re-entry. */
  public static double naturalSweepResidual(List<Card> own, Collection<? extends Card> removed,
      Suit primary) {
    var control = HoldingControl.analyze(own, List.copyOf(removed), Trump.NO_TRUMP, primary);
    return sweepResidual(own, removed, primary, control.topRun());
  }

  private static double sweepResidual(List<Card> own, Collection<? extends Card> removed,
      Suit primary, int rounds) {
    var mighty=Rules.mighty(Trump.NO_TRUMP);
    var outside=DeckFactory.create().stream()
        .filter(c->!own.contains(c)&&!removed.contains(c)&&!c.equals(mighty)).toList();
    int external=(int)outside.stream().filter(c->c instanceof StandardCard s&&s.suit()==primary).count();
    int capacity=Math.min(10,outside.size());
    // The ally seat is part of the forty unknown cards; sum the three opponents
    // expected excess lengths as a conservative upper estimate of residual pressure.
    double residual=0;
    for(int count=rounds+1;count<=Math.min(external,capacity);count++){
      residual+=3*(count-rounds)*choose(external,count)
          *choose(outside.size()-external,capacity-count)/choose(outside.size(),capacity);
    }
    return residual;
  }

  /**
   * 총으로 선을 넘긴 뒤 독립된 일반 탑카로 회수할 수 있어야 합니다.
   */
  public boolean hasIndependentReturn() {
    return !returnEntries.isEmpty();
  }
}
