package mighty.ai.preparation;

import java.util.*;
import mighty.game.rule.Rules;
import mighty.model.*;

/** 자기 13장으로 계산한 일반 카드의 상위 연결. 외부 카드의 좌석은 가정하지 않는다. */
record DiscardLine(Suit suit, List<StandardCard> held, List<StandardCard> outside,
    int tops, int rounds, int promoted, int exposedPoints) {

  static DiscardLine analyze(Suit suit, Trump trump, List<Card> kept, List<Card> buried) {
    var own = new ArrayList<StandardCard>();
    var out = new ArrayList<StandardCard>();
    int tops = 0, rounds = 0, promoted = 0, points = 0;
    var ranks = Rank.values();
    for (int i = ranks.length - 1; i >= 0; i--) {
      var card = new StandardCard(suit, ranks[i]);
      if (card.equals(Rules.mighty(trump)) || buried.contains(card)) continue;
      if (!kept.contains(card)) {
        out.add(card);
        continue;
      }
      own.add(card);
      if (out.isEmpty()) tops++;
      else points += card.points();
    }
    // 매 회전 상대 상위 한 장씩 빠지는 경로. 동시 소진이나 상대의 협조는 보장하지 않는다.
    // 이미 보유한 탑은 먼저 쓰고 그 뒤에는 낮은 카드로 상위를 유도한다.
    for (int n = Math.max(1, tops); n <= 3 && n < own.size(); n++) {
      int run = 0;
      for (int i = tops; i < own.size() - (n - tops); i++) {
        if (n < out.size() && out.get(n).rank().value() > own.get(i).rank().value()) break;
        run++;
      }
      if (run > 0) {
        rounds = n;
        promoted = run;
        break;
      }
    }
    return new DiscardLine(suit, List.copyOf(own), List.copyOf(out), tops, rounds, promoted, points);
  }

  int size() { return held.size(); }
  int loose() { return size() - tops; }
  StandardCard high() { return held.get(0); }
  StandardCard low() { return held.get(size() - 1); }
  boolean hasWater() { return loose() > 0 && low().points() == 0; }
  boolean developable() { return promoted > 0; }

  // A sweep takes one low card per seat, not necessarily a missing honor.
  // Inspect the next retained rank too, before crediting a continuous run.
  boolean exposedContinuation(int sweeps) {
    if (size() - sweeps <= tops + 1 || outside.size() <= tops + sweeps) return false;
    int next = held.get(tops + 1).rank().value();
    int gaps = 0;
    for (var card : outside) {
      if (card.rank().value() <= next) break;
      gaps++;
    }
    return gaps > sweeps + tops;
  }

  int runAfterSupport() {
    if (outside.isEmpty()) return size();
    int count = 0;
    for (var card : held) {
      if (outside.size() > 1 && outside.get(1).rank().value() > card.rank().value()) break;
      count++;
    }
    return count;
  }

  /** 기루·주력의 첫 장을 막는 외부 상위 수. */
  int blockers() {
    if (held.isEmpty()) return 0;
    return (int) outside.stream().filter(c -> c.rank().value() > high().rank().value()).count();
  }
}
