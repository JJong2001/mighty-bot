package mighty.ai.analysis;

import java.util.*;
import mighty.model.Card;

/** 한 관측의 합법 소유 마스크에 조건부인 균등 배분. 마지막 칸은 미확인 묻기일 수도 있다. */
public final class DealSpace {
  private final int[] capacity;
  private final Map<Card, Integer> domains;
  private final List<Card> order;
  private final Map<Integer, Double> counts = new HashMap<>();
  private final int all;

  public DealSpace(int[] capacity, Map<Card, Integer> domains) {
    if (capacity.length > 5 || Arrays.stream(capacity).anyMatch(n -> n < 0 || n > 10)
        || Arrays.stream(capacity).sum() != domains.size()) {
      throw new IllegalArgumentException("남은 칸과 카드 수가 맞지 않습니다.");
    }
    this.capacity = capacity.clone();
    this.domains = Map.copyOf(domains);
    all = (1 << capacity.length) - 1;
    if (domains.values().stream().anyMatch(mask -> (mask & ~all) != 0))
      throw new IllegalArgumentException("존재하지 않는 자리입니다.");
    order = domains.keySet().stream().sorted(Comparator
        .comparingInt((Card c) -> Integer.bitCount(domains.get(c)))
        .thenComparing(Card::toCode)).toList();
  }

  public double count() {
    return count(0, capacity.clone());
  }

  /** 여러 조건을 동시에 건다. 확정 제약과 모순되는 사건은 확률 0이다. */
  public OptionalDouble probability(Map<Card, Integer> allowed) {
    double total = count();
    if (total == 0 || !domains.keySet().containsAll(allowed.keySet())) return OptionalDouble.empty();
    var narrowed = new HashMap<>(domains);
    allowed.forEach((card, mask) -> narrowed.compute(card, (c, old) -> old & mask));
    return OptionalDouble.of(Math.min(1, new DealSpace(capacity, narrowed).count() / total));
  }

  private double count(int index, int[] left) {
    if (index == order.size()) return 1;
    int mask = domains.get(order.get(index));
    if (mask == all) {
      // 남은 카드가 전부 자유로우면 자리별 조합수의 곱으로 끝낸다.
      int remaining = order.size() - index;
      double ways = 1;
      for (int slots : left) {
        ways *= Combinations.choose(remaining, slots);
        remaining -= slots;
      }
      return ways;
    }
    int key = 0;
    for (int slots : left) key = key * 11 + slots;
    var known = counts.get(key);
    if (known != null) return known;
    double ways = 0;
    for (int row = 0; row < left.length; row++) {
      if ((mask & (1 << row)) == 0 || left[row] == 0) continue;
      left[row]--;
      ways += count(index + 1, left);
      left[row]++;
    }
    counts.put(key, ways);
    return ways;
  }

  /** 남은 완성 배분 수에 비례해 위치를 뽑아 앞 자리 우선 배정 편향을 방지한다. */
  public Optional<Map<Card, Integer>> sample(Random random) {
    if (count() == 0) return Optional.empty();
    int[] left = capacity.clone();
    var assigned = new LinkedHashMap<Card, Integer>();
    for (int i = 0; i < order.size(); i++) {
      Card card = order.get(i);
      int mask = domains.get(card);
      double target = random.nextDouble() * count(i, left);
      int selected = -1;
      for (int row = 0; row < left.length; row++) {
        if ((mask & (1 << row)) == 0 || left[row] == 0) continue;
        left[row]--;
        double ways = count(i + 1, left);
        left[row]++;
        if (ways == 0) continue;
        selected = row;
        target -= ways;
        if (target < 0) break;
      }
      if (selected < 0) throw new IllegalStateException("완성 가능한 배분이 없습니다.");
      left[selected]--;
      assigned.put(card, selected);
    }
    return Optional.of(Map.copyOf(assigned));
  }
}
