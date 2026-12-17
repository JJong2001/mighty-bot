package mighty.ai.bidding;

import java.util.concurrent.atomic.AtomicLongArray;
import java.util.concurrent.ConcurrentHashMap;
import mighty.ai.evaluation.FriendTrumpEntryAudit;
import mighty.game.bidding.Bid;

/** 요청 단위의 선택과 가상 대국 단계를 계측합니다. 실전 요청은 계측을 생략합니다. */
final class AuctionDiagnostics {
  enum Counter { BASE_CANDIDATES, EXTRA_CANDIDATES, DRAWS, ACCEPTED, REACTION_CALLS,
    ROUNDS, REUSED, BASE_PAIRS, EXTRA_PAIRS }
  enum Phase { DRAW, REACTION, BEFORE_KITTY, DISCARD, FRIEND, PLAY }
  enum Choice { NO_BASELINE, BASELINE, ADDITIONAL }
  enum Stop { NORMAL, EXTRA_LIMIT, HARD_LIMIT }

  private static final ThreadLocal<AuctionDiagnostics> ACTIVE = new ThreadLocal<>();
  final AtomicLongArray counts = new AtomicLongArray(Counter.values().length);
  final AtomicLongArray nanos = new AtomicLongArray(Phase.values().length);
  volatile Choice choice = Choice.NO_BASELINE;
  volatile Stop stop = Stop.NORMAL;
  volatile Thread worker;
  volatile String baseline = "";
  volatile String additional = "";
  volatile String disguise = "not completed";

  record EntryKey(Bid contract, FriendTrumpEntryAudit.Stage stage) {}
  record EntryOutcome(long deals, double settlement, long made) {}
  private final ConcurrentHashMap<EntryKey, EntryOutcome> friendEntries = new ConcurrentHashMap<>();

  void friendEntry(Bid contract, FriendTrumpEntryAudit.Stage stage, double settlement, boolean made) {
    friendEntries.merge(new EntryKey(contract, stage), new EntryOutcome(1L, settlement, made ? 1L : 0L),
        (a, b) -> new EntryOutcome(a.deals() + b.deals(), a.settlement() + b.settlement(), a.made() + b.made()));
  }

  java.util.Map<EntryKey, EntryOutcome> friendEntryOutcomes() {
    return java.util.Map.copyOf(friendEntries);
  }

  static void enter(AuctionDiagnostics trace) {
    if (trace != null) ACTIVE.set(trace);
  }

  static void exit() {
    ACTIVE.remove();
  }

  static AuctionDiagnostics active() {
    return ACTIVE.get();
  }

  static void count(Counter counter, int value) {
    var trace = active();
    if (trace != null) trace.counts.addAndGet(counter.ordinal(), value);
  }

  static long start() {
    return active() == null ? 0 : System.nanoTime();
  }

  static void end(Phase phase, long started) {
    if (started != 0) active().nanos.addAndGet(phase.ordinal(), System.nanoTime() - started);
  }
}
