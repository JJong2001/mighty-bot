package mighty.bridge;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/** 계산이 끝나기 전과 후의 상태, 중복 접수 및 계산 실패를 검증합니다. */
public final class BridgeDecisionsCheck {
  public static void main(String[] args) {
    List<Runnable> work = new ArrayList<>();
    AtomicInteger calculations = new AtomicInteger();
    AtomicReference<BridgeDecisions> service = new AtomicReference<>();
    BridgeDecisions decisions =
        new BridgeDecisions(
            work::add,
            request -> {
              calculations.incrementAndGet();
              String id = request.get("requestId").toString();
              require(service.get().status(id).get("state").equals("calculating"));
              if (request.containsKey("fail")) {
                throw new IllegalArgumentException("calculation failure");
              }
              return Map.of("requestId", id, "type", "pass");
            });
    service.set(decisions);

    Map<String, Object> request = new HashMap<>();
    request.put("requestId", "pending");
    request.put("contract", null);
    require(decisions.submit(request).get("state").equals("queued"));
    decisions.submit(new HashMap<>(request));
    require(work.size() == 1 && calculations.get() == 0);
    require(decisions.status("pending").get("state").equals("queued"));
    work.remove(0).run();
    Map<String, Object> completed = decisions.status("pending");
    require(completed.get("state").equals("completed"));
    require(completed.get("result").equals(Map.of("requestId", "pending", "type", "pass")));
    decisions.submit(request);
    require(work.isEmpty() && calculations.get() == 1);

    try {
      decisions.submit(Map.of("requestId", "pending", "hand", List.of("SA")));
      throw new AssertionError("Conflicting observation accepted");
    } catch (IllegalArgumentException expected) {
      require(work.isEmpty());
    }

    decisions.submit(Map.of("requestId", "failed", "fail", true));
    work.remove(0).run();
    require(decisions.status("failed").get("state").equals("failed"));
    require(decisions.status("failed").get("error").equals("calculation failure"));
    require(decisions.status("missing").get("state").equals("unknown"));
    System.out.println("PASS queued/calculating/completed/failed states and duplicate suppression");
  }

  private static void require(boolean condition) {
    if (!condition) {
      throw new AssertionError();
    }
  }
}
