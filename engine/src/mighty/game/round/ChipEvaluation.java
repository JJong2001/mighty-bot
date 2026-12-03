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
      if (pot < 0 || balances.values().stream().anyMatch(value -> value < 0)
          || !balances.keySet().containsAll(active)
          || active.stream().distinct().count() != active.size()) {
        throw new IllegalArgumentException("Invalid public chip ledger");
      }
    }
  }

  public record Frame(Table table, Seat declarer, List<Seat> numbering, long draw) {
    Seat physical(Seat seat) {
      return numbering.isEmpty() ? seat : numbering.get(seat.index());
    }
  }

  @FunctionalInterface
  public interface Scope extends AutoCloseable {
    @Override void close();
  }

  public static Frame current() {
    return CURRENT.get();
  }

  /** The inner evaluator seeds each allocation itself, so outer draw IDs are immaterial to its cache. */
  public static Frame cacheKey() {
    var frame = current();
    return frame == null ? null : new Frame(frame.table(), frame.declarer(), frame.numbering(), 0);
  }

  public static Scope bind(Table table, Seat actor) {
    return bind(new Frame(table, actor, List.of(), 0));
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
    return bind(frame == null ? null : new Frame(frame.table(), frame.physical(seat), frame.numbering(), frame.draw()));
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
    return bind(new Frame(frame.table(), frame.declarer(), List.copyOf(rotated), frame.draw()));
  }

  public static Scope withDraw(Object hands, Object kitty) {
    var frame = current();
    return bind(frame == null ? null : new Frame(frame.table(), frame.declarer(),
        frame.numbering(), Objects.hash(hands, kitty)));
  }

  public static int score(RoundResult round, boolean solo, Seat self) {
    var frame = current();
    if (frame == null) return RoundSettlement.nominal(round, solo).get(self);
    if (!frame.numbering().isEmpty()) {
      var captured = new LinkedHashMap<Seat, Integer>();
      round.captured().forEach((seat, points) -> captured.put(frame.physical(seat), points));
      round = new RoundResult(frame.physical(round.declarer()), round.contract(),
          round.friend().map(frame::physical), captured, round.discardedPoints());
    }
    return RoundSettlement.settle(round, solo, frame.table().balances(), frame.table().pot(),
        new Random(frame.draw())).net(frame.physical(self));
  }
}

