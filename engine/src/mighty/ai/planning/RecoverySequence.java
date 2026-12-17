package mighty.ai.planning;

import java.util.*;
import mighty.ai.analysis.HoldingControl;
import mighty.game.rule.Rules;
import mighty.model.*;

/**
 * 가정한 수순에 소비한 카드는 이후 회수 수단과 승구에서 제외한다.
 */
public record RecoverySequence(Set<Suit> entries, int winners) {

  public static RecoverySequence after(List<Card> own, List<Card> removed, Trump trump,
      Card... spent) {
    var left = new ArrayList<>(own);
    var gone = new ArrayList<>(removed);
    for (var card : spent) {
      if (!left.remove(card)) {
        throw new IllegalArgumentException("이미 소비했거나 보유하지 않은 카드");
      }
      gone.add(card);
    }
    var entries = EnumSet.noneOf(Suit.class);
    int winners = 0;
    for (var suit : Suit.values()) {
      int run = HoldingControl.analyze(left, gone, trump, suit).topRun();
      if (run > 0) {
        entries.add(suit);
      }
      winners += run;
    }
    return new RecoverySequence(Set.copyOf(entries), winners);
  }

  /**
   * 일반 탑카 기준이다. 실제 조커콜의 승패는 대국 평가에서 확인한다.
   */
  public static Optional<StandardCard> mightyFriendOpening(List<Card> own, List<Card> removed) {
    var nt = Trump.NO_TRUMP;
    return callOpening(own, removed, nt).filter(first -> own.size() - 2
        - after(own, removed, nt, first, Rules.gun(nt)).winners() <= 2);
  }

  public static Optional<StandardCard> callOpening(List<Card> own, List<Card> removed,
      Trump trump) {
    var gun = Rules.gun(trump);
    if (!own.contains(gun) || own.contains(Joker.INSTANCE) || removed.contains(Joker.INSTANCE)) {
      return Optional.empty();
    }
    return own.stream().filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
        .filter(
            c -> c.rank() == Rank.ACE && !c.equals(Rules.mighty(trump)) && !trump.matches(c.suit()))
        .max(Comparator.comparingInt(
                (StandardCard c) -> after(own, removed, trump, c, gun).entries().size())
            .thenComparingInt(c -> after(own, removed, trump, c, gun).winners())
            .thenComparing(Card::toCode));
  }
}
