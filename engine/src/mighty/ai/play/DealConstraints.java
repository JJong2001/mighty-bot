package mighty.ai.play;

import java.util.*;
import mighty.game.Seat;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DeclarerInfo;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.*;

/** 한 관측에서 네 문양과 특수카드가 공유하는 손패 칸. 행동 가중치는 넣지 않는다. */
final class DealConstraints {
  final List<Seat> seats;
  final Map<Card, Integer> domains = new LinkedHashMap<>();
  final int rows;
  final int[] capacity;
  final int[][] minimum;
  final int[][] maximum;
  private final Card mighty;
  boolean valid = true;

  DealConstraints(View view, CardKnowledge cards,
      java.util.function.Function<Card, Set<Seat>> candidates,
      java.util.function.ToIntFunction<Seat> remaining) {
    seats = view.context().playOrder().seats().stream()
        .filter(seat -> !seat.equals(view.self())).toList();
    rows = seats.size() + (view.privateInfo() instanceof DeclarerInfo ? 0 : 1);
    capacity = new int[rows];
    minimum = new int[rows][6];
    maximum = new int[rows][6];
    mighty = Rules.mighty(view.contract().trump());
    int[] totals = new int[6];
    for (int row = 0; row < seats.size(); row++) capacity[row] = remaining.applyAsInt(seats.get(row));
    if (rows > seats.size()) capacity[rows - 1] = 3;
    for (Card card : cards.outsideCards()) {
      int mask = 0;
      var holders = candidates.apply(card);
      for (int row = 0; row < seats.size(); row++)
        if (holders.contains(seats.get(row))) mask |= 1 << row;
      boolean called = view.friendSelection() instanceof CardFriend f && f.card().equals(card);
      if (rows > seats.size() && !called) mask |= 1 << (rows - 1);
      domains.put(card, mask);
      totals[category(card)]++;
    }
    if (Arrays.stream(capacity).sum() != domains.size()) {
      valid = false;
      return;
    }
    boolean changed;
    do {
      changed = pruneSaturatedSeats();
      if (!valid) return;
      initializeBounds();
      tightenBounds(totals);
      if (!valid) return;
      changed |= pruneByBounds();
    } while (valid && changed);
  }

  /** 일부 자리의 남은 칸이 전부 찼으면 다른 카드가 그 자리로 갈 수 없습니다. */
  private boolean pruneSaturatedSeats() {
    boolean changed = false;
    if (domains.containsValue(0)) {
      valid = false;
      return false;
    }
    for (int subset = 1; subset < (1 << rows); subset++) {
      int slots = 0, confined = 0;
      for (int row = 0; row < rows; row++) if ((subset & (1 << row)) != 0) slots += capacity[row];
      for (int mask : domains.values()) if ((mask & ~subset) == 0) confined++;
      if (confined > slots) {
        valid = false;
        return false;
      }
      if (confined != slots) continue;
      for (var entry : domains.entrySet()) {
        int mask = entry.getValue();
        if ((mask & ~subset) != 0 && (mask & subset) != 0) {
          entry.setValue(mask & ~subset);
          changed = true;
        }
      }
    }
    return changed;
  }

  private void initializeBounds() {
    for (int row = 0; row < rows; row++) {
      Arrays.fill(minimum[row], 0);
      Arrays.fill(maximum[row], 0);
      for (var entry : domains.entrySet())
        if ((entry.getValue() & (1 << row)) != 0) {
          int category = category(entry.getKey());
          maximum[row][category]++;
          if (Integer.bitCount(entry.getValue()) == 1) minimum[row][category]++;
        }
    }
  }

  /** 행은 한 사람의 손패 칸, 열은 네 문양·마이티·조커의 총 장수입니다. */
  private void tightenBounds(int[] totals) {
    boolean changed;
    do {
      changed = false;
      for (int row = 0; row < rows; row++)
        for (int category = 0; category < totals.length; category++) {
          int otherMin = 0, otherMax = 0, elseMin = 0, elseMax = 0;
          for (int c = 0; c < totals.length; c++)
            if (c != category) {
              otherMin += minimum[row][c];
              otherMax += maximum[row][c];
            }
          for (int r = 0; r < rows; r++)
            if (r != row) {
              elseMin += minimum[r][category];
              elseMax += maximum[r][category];
            }
          int lo =
              Math.max(
                  minimum[row][category],
                  Math.max(capacity[row] - otherMax, totals[category] - elseMax));
          int hi =
              Math.min(
                  maximum[row][category],
                  Math.min(capacity[row] - otherMin, totals[category] - elseMin));
          if (lo > hi) {
            valid = false;
            return;
          }
          changed |= lo != minimum[row][category] || hi != maximum[row][category];
          minimum[row][category] = lo;
          maximum[row][category] = hi;
        }
    } while (changed);
  }

  private boolean pruneByBounds() {
    boolean changed = false;
    for (int row = 0; row < rows; row++)
      for (int category = 0; category < 6; category++) {
        int possible = 0;
        for (var entry : domains.entrySet())
          if (category(entry.getKey()) == category && (entry.getValue() & (1 << row)) != 0)
            possible++;
        for (var entry : domains.entrySet())
          if (category(entry.getKey()) == category && (entry.getValue() & (1 << row)) != 0) {
            int before = entry.getValue();
            if (maximum[row][category] == 0) entry.setValue(before & ~(1 << row));
            else if (minimum[row][category] == possible) entry.setValue(1 << row);
            if (entry.getValue() == 0) {
              valid = false;
              return false;
            }
            changed |= before != entry.getValue();
          }
      }
    return changed;
  }

  int category(Card card) {
    if (card instanceof Joker) return 5;
    if (card.equals(mighty)) return 4;
    return ((StandardCard) card).suit().ordinal();
  }
}
