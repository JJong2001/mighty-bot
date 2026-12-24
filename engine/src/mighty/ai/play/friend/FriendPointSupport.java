package mighty.ai.play.friend;

import java.util.*;
import mighty.ai.play.*;
import mighty.game.action.Action;
import mighty.game.action.JokerLead;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.*;

/** 강제 점수 제출 위험을 줄이되 주공 운영 문양의 회수 연결은 남깁니다. */
final class FriendPointSupport {

  private FriendPointSupport() {}

  // 주공의 조커컴은 마지막 문양의 단서다. 숨은 주공 손패를 확정하지 않는다.
  static Optional<PlayDecision> keepLastCover(View view, PlayFacts facts, List<Action> legal) {
    if (view.contract().trump() != Trump.NO_TRUMP || view.hand().size() != 2
        || !(view.trick().get(0).action() instanceof JokerLead lead)
        || !view.trick().get(0).seat().equals(view.context().declarer())
        || !facts.allyWinning() || !facts.isSecured(facts.currentWinner().orElseThrow())) {
      return Optional.empty();
    }
    var follows = PlaySupport.ordinary(legal, view).stream()
        .filter(a -> ((StandardCard) a.card()).suit() == lead.declaredSuit()).toList();
    if (follows.size() != 2) return Optional.empty();
    var low = follows.stream().filter(a -> a.card().points() == 0).findFirst();
    if (low.isEmpty() || follows.stream().noneMatch(a -> a.card().points() > 0
        && facts.isSuitTop(a.card()))) return Optional.empty();
    int captured = view.context().history().stream().filter(t -> facts.teams().isAlly(t.winner()))
        .mapToInt(t -> t.points()).sum();
    if (captured + facts.trickPoints() + 1 >= view.contract().points()) return Optional.empty();
    var declarer = view.context().declarer();
    var outside = facts.cards().outsideCards(lead.declaredSuit());
    for (var water : outside) {
      if (!facts.locations().possibleHolders(water).contains(declarer)) continue;
      for (var higher : outside) {
        if (higher.rank().value() <= water.rank().value()) continue;
        for (var seat : facts.locations().possibleHolders(higher)) {
          if (facts.teams().isAlly(seat)) continue;
          boolean canKeep = facts.remainingSeats().contains(seat)
              ? outside.stream().filter(c -> !c.equals(water) && !c.equals(higher))
                  .anyMatch(c -> facts.locations().jointOwnership(
                      Map.of(water, declarer, higher, seat, c, seat)).orElse(0) > 0)
              : facts.locations().jointOwnership(Map.of(water, declarer, higher, seat)).orElse(0) > 0;
          if (canKeep) {
            return Optional.of(new PlayDecision(low.get(),
                "주공이 지정한 문양에 야당 상위가 남을 수 있어 마지막 구를 받을 탑을 남깁니다.", true));
          }
        }
      }
    }
    return Optional.empty();
  }

  static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> legal) {
    var winner = facts.currentWinner().orElseThrow();
    boolean ruff =
        winner.action().card() instanceof StandardCard c
            && view.contract().trump().matches(c.suit())
            && c.suit() != facts.conditions().leadSuit();
    if (!facts.allyWinning()
        || !(facts.isSecured(winner)
            || facts.isSuitTop(winner.action().card())
            || ruff
            || winner.action().card().equals(Rules.mighty(view.contract().trump()))
            || winner.action().card() instanceof Joker)) {
      return Optional.empty();
    }
    FriendResources resources = new FriendResources(view, facts);
    int strength = Rules.strength(winner.action().card(), facts.conditions());
    return PlaySupport.ordinary(legal, view).stream()
        .filter(a -> a.card().points() > 0)
        .filter(a -> PointExposurePlan.allows(view, facts, a))
        .filter(a -> !view.contract().trump().matches(((StandardCard) a.card()).suit()))
        .filter(a -> Rules.strength(a.card(), facts.conditions()) <= strength)
        .filter(a -> !resources.preserve((StandardCard) a.card()))
        .min(resources.supportOrder())
        .map(a -> new PlayDecision(a, "강제 추종이 가까운 문양부터 지원하고 주공의 연결 문양은 보존합니다."));
  }
}
