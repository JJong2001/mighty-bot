package mighty.ai.preparation;

import static mighty.ai.analysis.Combinations.choose;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import mighty.game.friend.CardFriend;
import mighty.model.StandardCard;

/**
 * 5인전 바닥 확인 직후 균등 배분. 문양을 끝까지 따라도 상위가 남을 수 있는 경우를 센다.
 */
record SuitExposure(List<StandardCard> threats, double possibleSurvival, double noReturn) {

  private record Counts(int outside, int higher, int rounds) {

  }

  // 동일한 장수 조합의 확률만 공유한다. 좌석, 손패, 대국 이력은 저장하지 않는다.
  private static final ConcurrentMap<Counts, Double> SURVIVAL = new ConcurrentHashMap<>();

  static SuitExposure after(DiscardLine line, CardFriend target, int rounds) {
    if (rounds < 0 || line.tops() >= line.size()) {
      throw new IllegalArgumentException("분석할 후속 카드와 유효한 회전 수가 필요합니다.");
    }
    var next = line.held().get(line.tops());
    var outside = line.outside().stream().filter(c -> !c.equals(target.card())).toList();
    var threats = outside.stream().filter(c -> c.rank().value() > next.rank().value()).toList();
    int n = outside.size();
    double survival = SURVIVAL.computeIfAbsent(
        new Counts(n, threats.size(), Math.min(rounds, n)), SuitExposure::survival);
    return new SuitExposure(threats, survival, choose(30, n) / choose(39, n));
  }

  private static double survival(Counts counts) {
    int n = counts.outside();
    int high = counts.higher();
    int rounds = counts.rounds();
    if (high == 0 || rounds >= n) {
      return 0;
    }
    // 지정 카드는 프렌드의 한 칸을 차지한다. 나머지 39칸에 해당 문양을 배분한다.
    double total = choose(39, n) * choose(n, high);
    double unsafe = 0;
    for (int a = 0; a <= Math.min(10, n); a++) {
      for (int b = 0; b <= Math.min(10, n - a); b++) {
        for (int c = 0; c <= Math.min(10, n - a - b); c++) {
          int friend = n - a - b - c;
          if (friend > 9) {
            continue;
          }
          int longSlots = (a > rounds ? a : 0) + (b > rounds ? b : 0) + (c > rounds ? c : 0);
          if (longSlots == 0) {
            continue;
          }
          double ways = choose(10, a) * choose(10, b) * choose(10, c) * choose(9, friend);
          // 합집합의 여사건을 빼서 같은 자리에 K·Q·J가 몰려도 한 번만 센다.
          unsafe += ways * (choose(n, high) - choose(n - longSlots, high));
        }
      }
    }
    return unsafe / total;
  }
}
