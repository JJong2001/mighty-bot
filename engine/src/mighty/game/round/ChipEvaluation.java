package mighty.game.round;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import mighty.game.Seat;

/** A public chip ledger, scoped to one real decision and its existing hypothetical rounds. */
public final class ChipEvaluation {
  private static final ThreadLocal<Frame> CURRENT = new ThreadLocal<>();

  private ChipEvaluation() {}

  public record Table(List<Seat> active, Map<Seat, Integer> balances, int pot) {
    public Table {
      active = List.copyOf(active);
      balances = Map.copyOf(balances);
      if (pot < 0
          || balances.values().stream().anyMatch(value -> value < 0)
          || !balances.keySet().containsAll(active)
          || active.stream().distinct().count() != active.size()) {
        throw new IllegalArgumentException("Invalid public chip ledger");
      }
    }
  }

  public record Frame(
      Table table, Seat declarer, List<Seat> numbering, long draw, ContinuationValue continuation) {
    Seat physical(Seat seat) {
      return numbering.isEmpty() ? seat : numbering.get(seat.index());
    }
  }

  @FunctionalInterface
  public interface Scope extends AutoCloseable {
    @Override
    void close();
  }

  public static Frame current() {
    return CURRENT.get();
  }

  /**
   * The inner evaluator seeds each allocation itself, so outer draw IDs are immaterial to its
   * cache.
   */
  public static Frame cacheKey() {
    var frame = current();
    return frame == null
        ? null
        : new Frame(frame.table(), frame.declarer(), frame.numbering(), 0, frame.continuation());
  }

  public static Scope bind(Table table, Seat actor) {
    return bind(table, actor, null);
  }

  /** Opt-in experiment for five active seats. The ordinary game binds only the public ledger. */
  public static Scope bind(Table table, Seat actor, ContinuationValue continuation) {
    if (continuation != null && (table.active().size() != 5 || table.balances().size() != 5)) {
      throw new IllegalArgumentException("Continuation model requires a five-player table");
    }
    return bind(new Frame(table, actor, List.of(), 0, continuation));
  }

  public static Scope roundOnly() {
    var frame = current();
    return bind(
        frame == null
            ? null
            : new Frame(frame.table(), frame.declarer(), frame.numbering(), frame.draw(), null));
  }

  public static Scope bind(Frame frame) {
    var previous = current();
    if (frame == null) CURRENT.remove();
    else CURRENT.set(frame);
    return () -> {
      if (previous == null) CURRENT.remove();
      else CURRENT.set(previous);
    };
  }

  public static Scope preparing(Seat seat) {
    var frame = current();
    return bind(
        frame == null
            ? null
            : new Frame(
                frame.table(),
                frame.physical(seat),
                frame.numbering(),
                frame.draw(),
                frame.continuation()));
  }

  /** The preparation evaluator builds rounds with the declarer at virtual seat zero. */
  public static Scope synthetic() {
    var frame = current();
    if (frame == null) return bind((Frame) null);
    var active = frame.table().active();
    if (active.size() != 5 || !active.contains(frame.declarer())) {
      throw new IllegalStateException("Cannot map five-player virtual seats");
    }
    var rotated = new ArrayList<Seat>(active.size());
    int index = active.indexOf(frame.declarer());
    for (int i = 0; i < active.size(); i++) rotated.add(active.get((index + i) % active.size()));
    return bind(
        new Frame(
            frame.table(),
            frame.declarer(),
            List.copyOf(rotated),
            frame.draw(),
            frame.continuation()));
  }

  public static Scope withDraw(Object hands, Object kitty) {
    var frame = current();
    return bind(
        frame == null
            ? null
            : new Frame(
                frame.table(),
                frame.declarer(),
                frame.numbering(),
                Objects.hash(hands, kitty),
                frame.continuation()));
  }

  public static int score(RoundResult round, boolean solo, Seat self) {
    return (int) score(round, solo, self, false);
  }

  public static double bidScore(RoundResult round, boolean solo, Seat self) {
    return score(round, solo, self, true);
  }

  public record Projection(int nominal, int immediate, java.util.Optional<Boolean> gameEnds) {}

  /** 기존 정산을 그대로 사용하며 원장 없는 호출에서는 종료 가능성을 만들어 내지 않습니다. */
  public static Projection projection(RoundResult round, boolean solo, Seat self) {
    int nominal = RoundSettlement.nominal(round, solo).get(self);
    var frame = current();
    if (frame == null) return new Projection(nominal, nominal, java.util.Optional.empty());
    var physical = physicalRound(round, frame);
    var payment =
        RoundSettlement.settle(
            physical,
            solo,
            frame.table().balances(),
            frame.table().pot(),
            new Random(frame.draw()));
    return new Projection(
        nominal,
        payment.net(frame.physical(self)),
        java.util.Optional.of(survivingTable(frame.table(), payment) == null));
  }

  private static RoundResult physicalRound(RoundResult round, Frame frame) {
    if (frame.numbering().isEmpty()) return round;
    var captured = new LinkedHashMap<Seat, Integer>();
    round.captured().forEach((seat, points) -> captured.put(frame.physical(seat), points));
    return new RoundResult(
        frame.physical(round.declarer()),
        round.contract(),
        round.friend().map(frame::physical),
        captured,
        round.discardedPoints());
  }

  private static double score(RoundResult round, boolean solo, Seat self, boolean bid) {
    var frame = current();
    if (frame == null) return RoundSettlement.nominal(round, solo).get(self);
    round = physicalRound(round, frame);
    var payment =
        RoundSettlement.settle(
            round, solo, frame.table().balances(), frame.table().pot(), new Random(frame.draw()));
    Seat actor = frame.physical(self);
    int immediate = payment.net(actor);
    if (!bid || frame.continuation() == null) return immediate;
    var after = survivingTable(frame.table(), payment);
    if (after == null) return immediate;
    return immediate + frame.continuation().estimate(after, actor, nextBidder(round));
  }

  public static Table survivingTable(Table before, RoundSettlement.Actual payment) {
    var balances = new LinkedHashMap<Seat, Integer>();
    for (var entry : before.balances().entrySet()) {
      int balance = entry.getValue() + payment.net(entry.getKey());
      if (balance <= 0) return null;
      balances.put(entry.getKey(), balance);
    }
    return new Table(before.active(), balances, payment.potRemaining());
  }

  public static Seat nextBidder(RoundResult round) {
    return round.succeeded() ? round.declarer() : round.friend().orElse(round.declarer());
  }
}
