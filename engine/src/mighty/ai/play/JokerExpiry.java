package mighty.ai.play;

import java.util.*;
import mighty.game.Role;
import mighty.game.action.*;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.Joker;
import mighty.model.StandardCard;

/** 역할별 운영과 동료 보호가 조커의 마지막 활성 차례를 우회하지 않도록 공통 진입점에서 처리합니다. */
final class JokerExpiry {

  private JokerExpiry() {}

  static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> legal) {
    if (view.trickNumber().value() != 9) {
      return Optional.empty();
    }
    if (FriendSupportIntent.preserveJoker(view, facts)) {
      return Optional.empty();
    }
    var jokers = legal.stream().filter(a -> a.card() instanceof Joker).toList();
    if (jokers.isEmpty()) {
      return Optional.empty();
    }
    if (view.trick().isEmpty()) {
      return Optional.of(
          new PlayDecision(
              PlaySupport.jokerLead(jokers, view, facts), "9구 조커 사용 기한을 역할별 운영보다 먼저 처리합니다."));
    }
    var points = oppositionPointSupport(view, facts, legal);
    if (points.isPresent()) {
      return points;
    }
    boolean wins = facts.winningActions().stream().anyMatch(a -> a.card() instanceof Joker);
    // 콜 등으로 조커가 죽었고 다른 카드로 이길 수 있다면 기한만으로 승리를 포기하지 않습니다.
    if (wins || facts.allyWinning() || facts.winningActions().isEmpty()) {
      return Optional.of(new PlayDecision(jokers.get(0), "조커를 10구에 남기지 않고 마지막 활성 기회에 사용합니다."));
    }
    return Optional.empty();
  }

  private static Optional<PlayDecision> oppositionPointSupport(
      View view, PlayFacts facts, List<Action> legal) {
    if (view.role() != Role.OPPOSITION) {
      return Optional.empty();
    }
    var winner = facts.currentWinner().orElseThrow();
    boolean alliedWin = facts.allyWinning() && facts.isSecured(winner);
    if (!alliedWin) {
      // 뒤 야당이 합법적으로 이길 근거가 있는 경우도 점수를 실을 수 있습니다.
      alliedWin =
          new TrickContinuation(view, facts)
              .alliedFollowBehind()
              .filter(TrickContinuation.FollowOpportunity::alliedEvidenceDominates)
              .isPresent();
    }
    if (!alliedWin) {
      return Optional.empty();
    }
    var points =
        PlaySupport.ordinary(legal, view).stream()
            .filter(action -> action.card().points() > 0)
            .filter(action -> !winsLastTrick((StandardCard) action.card(), view, facts))
            .toList();
    return points.isEmpty()
        ? Optional.empty()
        : Optional.of(new PlayDecision(
            PlaySupport.cheapest(points, view), "야당이 잡을 9구에 점수를 싣고 조커를 마지막 구에 남깁니다."));
  }

  private static boolean winsLastTrick(StandardCard card, View view, PlayFacts facts) {
    var trump = view.contract().trump();
    return trump.matches(card.suit())
        && facts.isSuitTop(card)
        && !facts.cards().outsideCards().contains(Rules.mighty(trump));
  }
}
