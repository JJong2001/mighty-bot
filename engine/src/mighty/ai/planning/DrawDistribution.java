package mighty.ai.planning;

import static mighty.ai.analysis.Combinations.choose;

final class DrawDistribution {
  private DrawDistribution() {}

  static double controlProbability(int length, int remaining, int blockers) {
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

}
