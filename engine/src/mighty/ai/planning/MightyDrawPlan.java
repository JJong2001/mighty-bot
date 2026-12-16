package mighty.ai.planning;

import static mighty.ai.analysis.Combinations.choose;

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
    double control = controlProbability(length, remaining, blockers);
    if (control <= 0.5) {
      return Optional.empty();
    }
    return Optional.of(new MightyDrawPlan(List.copyOf(run), List.copyOf(signals), loose, control));
  }

  private static double controlProbability(int length, int remaining, int blockers) {
    // 마이티를 끝까지 숨겨도 주공에게 연속 탑카가 한 장 이상 남아야 한다.
    double safe = 0;
    for (int held = 0; held <= length - 2; held++) {
      double ways = choose(9, held) * choose(30, remaining - held);
      if (ways == 0 || blockers == 0) {
        safe += ways;
        continue;
      }
      // 나머지 세 자리 중 연속 탑카를 다 돌린 뒤에도 삽이 남는 자리는
      // 중간 랭크를 지킬 수 있다. 그 자리에 막는 카드가 하나도 없어야 한다.
      int rest = remaining - held;
      for (int a = 0; a <= rest; a++) {
        for (int b = 0; b <= rest - a; b++) {
          int c = rest - a - b;
          int forced = held + (a <= length ? a : 0) + (b <= length ? b : 0)
              + (c <= length ? c : 0);
          safe += choose(9, held) * choose(10, a) * choose(10, b) * choose(10, c)
              * choose(forced, blockers) / choose(remaining, blockers);
        }
      }
    }
    return safe / choose(39, remaining);
  }

  public boolean allows(Bid bid) {
    // 야당 마이티와 주공이 낸 삽 점수를 함께 잃는 경우를 감당한다.
    return bid.trump() == NT && Bid.MAX_POINTS - bid.points() >= MIGHTY.points() + run.get(0)
        .points();
  }
}
