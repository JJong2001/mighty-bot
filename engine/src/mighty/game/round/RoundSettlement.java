package mighty.game.round;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.model.Trump;

/** 카드 득점에서 테이블탑의 정산 원액과 잔고 한도를 계산합니다. */
public final class RoundSettlement {

  private RoundSettlement() {}

  public static Map<Seat, Integer> nominal(RoundResult result, boolean declaredSolo) {
    int contract = result.contract().points();
    int difference = result.teamPoints() - contract;
    int base =
        result.succeeded()
            ? difference + 2 * (contract - Bid.MIN_POINTS)
            : difference <= -10 ? -15 : difference;
    int unit =
        base
            * (result.contract().trump() == Trump.NO_TRUMP ? 2 : 1)
            * (declaredSolo ? 2 : 1)
            * (contract == Bid.MAX_POINTS ? 2 : 1);
    Map<Seat, Integer> amounts = new LinkedHashMap<>();
    for (Seat seat : result.captured().keySet()) {
      int amount =
          seat.equals(result.declarer())
              ? (result.friend().isPresent() ? 2 : 4) * unit
              : result.friend().filter(seat::equals).isPresent() ? unit : -unit;
      amounts.put(seat, amount);
    }
    return Map.copyOf(amounts);
  }

  /** 부족분의 배분 방식은 테이블의 별도 선택이므로 징수액과 받을 상한을 제공한다. */
  public static CollectionResult collect(
      RoundResult result, boolean declaredSolo, Map<Seat, Integer> balances) {
    Map<Seat, Integer> losses = new LinkedHashMap<>();
    Map<Seat, Integer> claims = new LinkedHashMap<>();
    int collected = 0;
    int wanted = 0;
    for (var entry : nominal(result, declaredSolo).entrySet()) {
      Seat seat = entry.getKey();
      int amount = entry.getValue();
      if (amount > 0) {
        claims.put(seat, amount);
        wanted += amount;
      } else {
        int payment =
            seat.equals(result.declarer())
                ? -amount
                : Math.min(Math.max(0, balances.getOrDefault(seat, 40)), -amount);
        losses.put(seat, -payment);
        collected += payment;
      }
    }
    return new CollectionResult(losses, claims, collected, wanted);
  }

  /** Collect the round's actual transfers and settle any pot payable this round. */
  public static Actual settle(
      RoundResult result,
      boolean declaredSolo,
      Map<Seat, Integer> balances,
      int pot,
      RandomGenerator dice) {
    if (pot < 0 || !balances.keySet().containsAll(result.captured().keySet())) {
      throw new IllegalArgumentException("정산에 필요한 잔고 또는 딜미스 팟이 없습니다.");
    }
    var collection = collect(result, declaredSolo, balances);
    var ordinary = new LinkedHashMap<>(collection.losses());
    var receivers = collection.claims();
    int remaining = collection.collected();
    if (collection.shortage() == 0) {
      ordinary.putAll(receivers);
      remaining = 0;
    } else {
      boolean team =
          receivers.containsKey(result.declarer())
              && result.friend().filter(receivers::containsKey).isPresent();
      // 여당의 수금액은 3칩씩 2:1로 나누고, 끝수는 작은 잔고부터 한 칩씩 받습니다.
      for (var entry : receivers.entrySet()) {
        int chips = team
            ? collection.collected() / 3 * (entry.getKey().equals(result.declarer()) ? 2 : 1)
            : (int) ((long) collection.collected() * entry.getValue() / collection.wanted());
        ordinary.put(entry.getKey(), chips);
        remaining -= chips;
      }
      var eligible = receivers.keySet().stream()
          .filter(seat -> ordinary.get(seat) < receivers.get(seat)).toList();
      for (var seat : payoutOrder(eligible, balances, dice)) {
        if (remaining == 0) break;
        ordinary.merge(seat, 1, Integer::sum);
        remaining--;
      }
    }
    if (remaining != 0) throw new IllegalStateException("정산 잔여 칩을 배분하지 못했습니다.");
    var bonus = new LinkedHashMap<Seat, Integer>();
    boolean ended = balances.entrySet().stream()
        .anyMatch(entry -> entry.getValue() + ordinary.getOrDefault(entry.getKey(), 0) <= 0);
    if (pot != 0 && result.succeeded()) {
      int friendShare = result.friend().isPresent() ? friendPotShare(pot) : 0;
      bonus.put(result.declarer(), pot - friendShare);
      result.friend().ifPresent(seat -> bonus.put(seat, friendShare));
      pot = 0;
    } else if (pot != 0 && ended) {
      var opposition = result.captured().keySet().stream()
          .filter(seat -> !seat.equals(result.declarer())
              && result.friend().filter(seat::equals).isEmpty()).toList();
      var order = payoutOrder(opposition, balances, dice);
      for (int i = 0; i < order.size(); i++) {
        bonus.put(order.get(i), pot / order.size() + (i < pot % order.size() ? 1 : 0));
      }
      pot = 0;
    }
    return new Actual(Map.copyOf(ordinary), Map.copyOf(bonus), pot);
  }

  private static List<Seat> payoutOrder(
      List<Seat> seats, Map<Seat, Integer> balances, RandomGenerator dice) {
    var order = new ArrayList<>(seats);
    order.sort(Comparator.comparingInt((Seat seat) -> balances.get(seat))
        .thenComparingInt(Seat::index));
    for (int from = 0; from < order.size();) {
      int end = from + 1;
      while (end < order.size() && balances.get(order.get(from)).equals(balances.get(order.get(end)))) {
        end++;
      }
      for (int i = end - 1; i > from; i--) {
        java.util.Collections.swap(order, i, from + dice.nextInt(i - from + 1));
      }
      from = end;
    }
    return order;
  }

  public static int friendPotShare(int pot) {
    return Math.min(5, (int) (2L * pot / 5));
  }

  public record Actual(Map<Seat, Integer> ordinary, Map<Seat, Integer> bonus, int potRemaining) {
    public int net(Seat seat) {
      return ordinary.getOrDefault(seat, 0) + bonus.getOrDefault(seat, 0);
    }
  }

  public record CollectionResult(
      Map<Seat, Integer> losses, Map<Seat, Integer> claims, int collected, int wanted) {

    public CollectionResult {
      losses = Map.copyOf(losses);
      claims = Map.copyOf(claims);
    }

    public int shortage() {
      return wanted - collected;
    }
  }
}
