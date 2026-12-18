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
            (request, deadline) -> {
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
    require(decisions.submit(request, null).get("state").equals("queued"));
    decisions.submit(new HashMap<>(request), null);
    require(work.size() == 1 && calculations.get() == 0);
    require(decisions.status("pending").get("state").equals("queued"));
    work.remove(0).run();
    Map<String, Object> completed = decisions.status("pending");
    require(completed.get("state").equals("completed"));
    require(completed.get("result").equals(Map.of("requestId", "pending", "type", "pass")));
    decisions.submit(request, null);
    require(work.isEmpty() && calculations.get() == 1);

    try {
      decisions.submit(Map.of("requestId", "pending", "hand", List.of("SA")), null);
      throw new AssertionError("Conflicting observation accepted");
    } catch (IllegalArgumentException expected) {
      require(work.isEmpty());
    }

    decisions.submit(Map.of("requestId", "failed", "fail", true), null);
    work.remove(0).run();
    require(decisions.status("failed").get("state").equals("failed"));
    require(decisions.status("failed").get("error").equals("calculation failure"));
    require(decisions.status("missing").get("state").equals("unknown"));
    long expired = System.nanoTime() - 1;
    var expiredBid = Map.<String, Object>of("requestId", "expired-bid", "phase", "bidding");
    require(decisions.submit(expiredBid, expired).get("state").equals("completed"));
    require(calculations.get() == 3);
    work.remove(0).run();
    require(calculations.get() == 3);
    var seats = List.of("Red", "White", "Blue", "Green", "Yellow");
    var bidding = new HashMap<String, Object>(Map.of(
        "requestId", "expired-real-bid", "phase", "bidding",
        "self", "Green", "opening", "Green", "order", seats, "active", seats,
        "hand", List.of("C8", "CJ", "DA", "DK", "DQ", "H3", "H4", "S10", "S2", "SA"),
        "score", 40, "auction", List.of()));
    var opening = BotBridge.choose(bidding, expired);
    require(opening.get("type").equals("bid"));
    bidding.put("self", "Yellow");
    bidding.put("auction", List.of(Map.of("color", "Green", "type", "bid",
        "points", opening.get("points"), "trump", opening.get("trump"))));
    require(BotBridge.choose(bidding, expired).get("type").equals("pass"));
    explicitReturnSurvivesTabletopDiscardThenAfter(seats);
    System.out.println("PASS queued/calculating/completed/failed states, duplicate suppression, and public return");
  }

  private static void explicitReturnSurvivesTabletopDiscardThenAfter(List<String> seats) {
    var opening = new mighty.game.bidding.Bid(16, mighty.model.Trump.NO_TRUMP);
    var signal = new mighty.game.bidding.Bid(20, mighty.model.Trump.CLUB);
    var target = new mighty.game.bidding.Bid(20, mighty.model.Trump.NO_TRUMP);
    var self = new mighty.game.Seat(0);
    var kept = mighty.data.CardParser.parseList("SA JK CA CQ C9 C7 DK DQ DJ D8");
    var buried = mighty.data.CardParser.parseList("C4 S8 SJ");
    var seen = new ArrayList<>(kept);
    seen.addAll(buried);
    var view = new mighty.game.observation.DiscardView(self, opening, seen);
    var plan = new mighty.ai.preparation.PreparationPlan(target, buried,
        new mighty.game.friend.CardFriend(mighty.data.CardParser.parse("DA")),
        "named call", java.util.Optional.of((mighty.model.StandardCard) mighty.data.CardParser.parse("D8")),
        java.util.Optional.empty(), java.util.Optional.of(mighty.model.Suit.CLUB));
    var declarations = mighty.ai.preparation.PreparationDeclarations.discardDeclarations(
        view, opening, List.of(opening), plan);
    var pending = new BridgePreparationPlans(new mighty.ai.preparation.PreparationPlanner());
    pending.remember("signal-board", seats, view, List.of(opening), plan, declarations);
    // Tabletop buries first, then applies AFTER response declarations in order.
    var after = new mighty.game.observation.FriendView(self, opening, kept, buried, List.of(opening), List.of());
    require(pending.resume("signal-board", seats, after).orElseThrow().declarations().equals(List.of(signal, target)));
    var end = new mighty.game.observation.FriendView(self, target, kept, buried, List.of(opening, signal, target), List.of());
    require(pending.resume("signal-board", seats, end).orElseThrow().declarations().isEmpty());
    require(pending.promotionPlan("signal-board", seats, end).orElseThrow().equals(plan));
  }

  private static void require(boolean condition) {
    if (!condition) {
      throw new AssertionError();
    }
  }
}
