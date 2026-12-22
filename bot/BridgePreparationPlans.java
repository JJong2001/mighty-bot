package mighty.bridge;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import mighty.ai.preparation.ContractResolution;
import mighty.ai.preparation.PreparationPlan;
import mighty.ai.preparation.PreparationDeclarations;
import mighty.ai.preparation.PreparationPlanner;
import mighty.game.GamePhase;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.ContractChangeRules;
import mighty.game.bidding.PublicBid;
import mighty.game.observation.DiscardView;
import mighty.game.observation.FriendView;
import mighty.model.Card;

/** 따로 도착하는 버림과 공약 요청을 같은 주공의 준비 계획으로 연결합니다. */
final class BridgePreparationPlans {
  private static final long RETENTION_NANOS = Duration.ofMinutes(10).toNanos();
  private static final int MAX_PLANS = 128;
  private final LinkedHashMap<Key, Pending> plans = new LinkedHashMap<>();
  private final PreparationPlanner planner;

  BridgePreparationPlans(PreparationPlanner planner) {
    this.planner = planner;
  }

  void remember(
      String roundId, List<String> order, DiscardView view, List<Bid> history,
      PreparationPlan plan, List<Bid> beforeDiscard) {
    var key = key(roundId, order, view.self(), view.hand(), view.auction());
    var published = new ArrayList<>(history);
    append(published, beforeDiscard);
    var target = plan.contract();
    var kept = new ArrayList<>(view.hand());
    kept.removeAll(plan.discarded());
    var plannedView = new FriendView(
        view.self(), target, kept, plan.discarded(), published, view.auction());
    if (plan.exactFriend()) {
      append(published, PreparationDeclarations.declarationSequence(
          plannedView, published.get(0), published, plan));
    } else if (plan.publicReturn().isEmpty()) {
      append(published, planner.resolvePreparedContract(
          plannedView, published.get(0), published, target).declarations());
    }
    long now = System.nanoTime();
    var pending = new Pending(
        now, target, Set.copyOf(plan.discarded()), history.size(), List.copyOf(published),
        view.auction(), plan);
    synchronized (this) {
      plans.values().removeIf(previous -> now - previous.created() > RETENTION_NANOS);
      plans.put(key, pending);
      if (plans.size() > MAX_PLANS) {
        plans.remove(plans.keySet().iterator().next());
      }
    }
  }

  /** 첫 수에는 공약·버림·프렌드가 모두 일치하는 준비 계획만 사용합니다. */
  synchronized Optional<PreparationPlan> promotionPlan(
      String roundId, List<String> order, FriendView view) {
    var seen = new ArrayList<>(view.hand());
    seen.addAll(view.discardedCards());
    var pending = plans.get(key(roundId, order, view.self(), seen, view.auction()));
    if (pending == null && !roundId.isBlank()) {
      // 테이블탑의 이전 준비 요청은 roundId를 보내지 않을 수 있습니다.
      pending = plans.get(key("", order, view.self(), seen, view.auction()));
    }
    if (pending == null || System.nanoTime() - pending.created() > RETENTION_NANOS
        || (pending.plan().openingLead().isEmpty() && !pending.plan().exactFriend())
        || !pending.contract().equals(view.contract())
        || !pending.discarded().equals(Set.copyOf(view.discardedCards()))
        || !pending.history().equals(view.contractHistory())
        || !pending.auction().equals(view.auction())) return Optional.empty();
    return Optional.of(mighty.ai.preparation.NoTrumpJokerOpening.finish(pending.plan(), view.hand()));
  }

  Optional<ContractResolution> resume(String roundId, List<String> order, FriendView view) {
    var seen = new ArrayList<>(view.hand());
    seen.addAll(view.discardedCards());
    var key = key(roundId, order, view.self(), seen, view.auction());
    Pending pending;
    synchronized (this) {
      pending = plans.get(key);
    }
    if (pending == null || System.nanoTime() - pending.created() > RETENTION_NANOS) {
      return Optional.empty();
    }
    if (!pending.discarded().equals(Set.copyOf(view.discardedCards()))) {
      throw new IllegalArgumentException("실제 버림이 선택한 준비 계획과 다릅니다.");
    }
    if (!view.auction().isEmpty() && !view.auction().equals(pending.auction())) {
      throw new IllegalArgumentException("공개 입찰 이력이 선택한 준비 계획과 다릅니다.");
    }
    var history = pending.history();
    var target = pending.contract();
    var award = history.get(0);
    var actual = view.contractHistory();
    int published = actual.size();
    if (published < pending.originalHistorySize() || published > history.size()
        || !actual.equals(history.subList(0, published))
        || !view.contract().equals(actual.get(published - 1))) {
      throw new IllegalArgumentException("현재 공약 이력이 선택한 준비 계획과 다릅니다.");
    }
    var remaining = history.subList(published, history.size());
    var current = view.contract();
    for (var next : remaining) {
      if (!ContractChangeRules.canChange(award, current, next, GamePhase.FRIEND)) {
        throw new IllegalArgumentException("선택한 준비 공약을 현재 상태에서 적용할 수 없습니다.");
      }
      current = next;
    }
    if (!current.equals(target)) {
      throw new IllegalStateException("준비 계획이 선택한 공약으로 끝나지 않습니다.");
    }
    return Optional.of(new ContractResolution(target, remaining));
  }

  private static void append(List<Bid> history, List<Bid> declarations) {
    for (var next : declarations) {
      if (!history.get(history.size() - 1).equals(next)) history.add(next);
    }
  }

  private static Key key(
      String roundId, List<String> order, Seat self, List<Card> seen, List<PublicBid> auction) {
    return new Key(
        roundId, List.copyOf(order), self, Set.copyOf(seen),
        roundId.isBlank() ? List.copyOf(auction) : List.of(),
        mighty.game.round.ChipEvaluation.cacheKey(),
        mighty.ai.evaluation.EvaluationOptions.snapshot());
  }

  private record Key(
      String roundId, List<String> order, Seat self, Set<Card> seen, List<PublicBid> auction,
      mighty.game.round.ChipEvaluation.Frame ledger, java.util.Map<String, String> options) {}

  private record Pending(
      long created, Bid contract, Set<Card> discarded, int originalHistorySize, List<Bid> history,
      List<PublicBid> auction, PreparationPlan plan) {}
}
