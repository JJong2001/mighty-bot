package mighty.ai.planning;

import java.util.*;
import mighty.ai.analysis.HoldingControl;
import mighty.game.bidding.Bid;
import mighty.game.rule.Rules;
import mighty.model.*;

/**
 * 조커프 노기루에서 마이티를 뽑은 뒤의 승구와 독립 회수 문양을 검증한다.
 */
public record MightyDrawPlan(List<StandardCard> run, List<StandardCard> signals,
                             int loose, double controlProbability) {

  private static final Trump NT = Trump.NO_TRUMP;
  public static final StandardCard MIGHTY = Rules.mighty(NT);
  public static final Suit PRIMARY = MIGHTY.suit();

  public static Optional<MightyDrawPlan> find(List<Card> kept, List<Card> buried) {
    if (kept.contains(MIGHTY) || kept.contains(Joker.INSTANCE)
        || buried.contains(MIGHTY) || buried.contains(Joker.INSTANCE)) {
      return Optional.empty();
    }
    var held = kept.stream().map(StandardCard.class::cast)
        .sorted(Comparator.comparingInt((StandardCard c) -> c.rank().value()).reversed()).toList();
    var spades = held.stream().filter(c -> c.suit() == PRIMARY).toList();
    int length = HoldingControl.analyze(kept, buried, NT, PRIMARY).topRun();
    // 연속 상위 세 장을 확보해야 두 장의 받침을 가진 마이티까지 뽑을 수 있다.
    if (length < 3) {
      return Optional.empty();
    }
    var run = spades.subList(0, length);
    int remaining = Rank.values().length - 1 - spades.size()
        - (int) buried.stream().filter(c -> c instanceof StandardCard s && s.suit() == PRIMARY)
        .count();

    int entries = 0;
    int loose = 0;
    var signals = new ArrayList<StandardCard>();
    for (var suit : Suit.values()) {
      if (suit == PRIMARY) {
        continue;
      }
      var side = held.stream().filter(c -> c.suit() == suit).toList();
      if (side.isEmpty()) {
        continue;
      }
      int tops = HoldingControl.analyze(kept, buried, NT, suit).topRun();
      loose += side.size() - tops;
      if (side.get(0).rank() != Rank.ACE) {
        continue;
      }
      entries++;
      side.stream().skip(tops).filter(c -> c.points() == 0)
          .min(Comparator.comparingInt(c -> c.rank().value())).ifPresent(signals::add);
    }
    // 한 문양의 A가 강제로 따라 나가더라도 다른 회수 문양이 남아야 한다.
    if (entries < 2 || loose > 2 || loose > 0 && signals.isEmpty()) {
      return Optional.empty();
    }
    // 주력의 하위 묶음은 확정 물패로 세지 않고 외부 장벽이 남는 분포를 계산한다.
    int blockers = 0;
    if (spades.size() > length) {
      int low = spades.get(spades.size() - 1).rank().value();
      blockers = Rank.KING.value() - low - (spades.size() - 1)
          - (int) buried.stream().filter(c -> c instanceof StandardCard s && s.suit() == PRIMARY
          && s.rank().value() > low).count();
    }
    double control = DrawDistribution.controlProbability(length, remaining, blockers);
    return Optional.of(new MightyDrawPlan(List.copyOf(run), List.copyOf(signals), loose, control));
  }

  public List<StandardCard> leads() {
    if (run.get(run.size() - 1).points() > 0) {
      return run;
    }
    var lowFirst = new ArrayList<>(run);
    Collections.reverse(lowFirst);
    return List.copyOf(lowFirst);
  }

  public boolean allows(Bid bid) {
    // 홉노는 마쪼프나 비점수 피격 경로까지 실제 정산에서 비교한다.
    return bid.trump() == NT && bid.points() < Bid.MAX_POINTS;
  }
}
