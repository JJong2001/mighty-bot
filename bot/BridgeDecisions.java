package mighty.bridge;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.Function;

/** 계산 요청을 한 번 실행하고, 결과를 기다리는 클라이언트에 진행 상태를 제공합니다. */
final class BridgeDecisions {
  private static final long RETENTION_NANOS = java.time.Duration.ofMinutes(10).toNanos();
  private final ConcurrentHashMap<String, Decision> decisions = new ConcurrentHashMap<>();
  private final Executor executor;
  private final Function<Map<String, Object>, Map<String, Object>> calculate;

  BridgeDecisions(Executor executor, Function<Map<String, Object>, Map<String, Object>> calculate) {
    this.executor = executor;
    this.calculate = calculate;
  }

  Map<String, Object> submit(Map<String, Object> request) {
    String id = Objects.toString(request.get("requestId"), "");
    if (id.isBlank() || id.length() > 512) {
      throw new IllegalArgumentException("Invalid requestId");
    }
    long now = System.nanoTime();
    decisions.entrySet().removeIf(entry -> entry.getValue().expired(now));
    Decision decision =
        decisions.computeIfAbsent(
            id,
            key -> {
              Decision created = new Decision(request);
              executor.execute(() -> created.run(calculate));
              return created;
            });
    if (!decision.request.equals(request)) {
      throw new IllegalArgumentException("requestId already belongs to another observation");
    }
    return decision.status(id);
  }

  Map<String, Object> status(String id) {
    Decision decision = decisions.get(id);
    return decision == null ? Map.of("requestId", id, "state", "unknown") : decision.status(id);
  }

  private static final class Decision {
    private final Map<String, Object> request;
    private final long created = System.nanoTime();
    private volatile String state = "queued";
    private Map<String, Object> result;
    private String error;
    private volatile long finished;

    private Decision(Map<String, Object> request) {
      this.request = java.util.Collections.unmodifiableMap(new java.util.LinkedHashMap<>(request));
    }

    private void run(Function<Map<String, Object>, Map<String, Object>> calculate) {
      state = "calculating";
      try {
        result = calculate.apply(request);
        state = "completed";
      } catch (Exception exception) {
        error = Objects.toString(exception.getMessage(), exception.getClass().getSimpleName());
        state = "failed";
      } finally {
        finished = System.nanoTime();
      }
    }

    private Map<String, Object> status(String id) {
      String current = state;
      long elapsed = (System.nanoTime() - created) / 1_000_000;
      if (current.equals("completed")) {
        return Map.of(
            "requestId", id, "state", current, "elapsedMillis", elapsed, "result", result);
      }
      if (current.equals("failed")) {
        return Map.of("requestId", id, "state", current, "elapsedMillis", elapsed, "error", error);
      }
      return Map.of("requestId", id, "state", current, "elapsedMillis", elapsed);
    }

    private boolean expired(long now) {
      return finished != 0 && now - finished > RETENTION_NANOS;
    }
  }
}
