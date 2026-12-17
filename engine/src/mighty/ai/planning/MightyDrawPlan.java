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
    if (length < 2) {
      return Optional.empty();
    }
    var run = spades.subList(0, length);
    int remaining = Rank.values().length - 1 - spades.size()
        - (int) buried.stream().filter(c -> c instanceof StandardCard s && s.suit() == PRIMARY)
        .count();

    int entries = 0;
    int loose = spades.size() - length;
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
    // 신호용 사이드 물패를 제외하면 비연속 삽은 최대 한 장이다.
    int blockers = 0;
    if (spades.size() > length) {
      int low = spades.get(length).rank().value();
      blockers = Rank.KING.value() - low - length
          - (int) buried.stream().filter(c -> c instanceof StandardCard s && s.suit() == PRIMARY
          && s.rank().value() > low).count();
    }
    double control = DrawDistribution.controlProbability(length, remaining, blockers);
    if (control <= 0.5) {
      return Optional.empty();
    }
    return Optional.of(new MightyDrawPlan(List.copyOf(run), List.copyOf(signals), loose, control));
  }

  public boolean allows(Bid bid) {
    // 야당 마이티와 주공이 낸 삽 점수를 함께 잃는 경우를 감당한다.
    return bid.trump() == NT && Bid.MAX_POINTS - bid.points() >= MIGHTY.points() + run.get(0)
        .points();
  }
}
