package mighty.ai.play;

import java.util.Comparator;
import java.util.List;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.Joker;

import mighty.model.Trump;

/** 현재 점수 확보와 이후 통제 장수를 비교합니다. 구 번호와 상대적 자리를 제한하지 않습니다. */
final class ScoreOpportunity {
  private ScoreOpportunity() {}

  static PlayDecision compare(View view, PlayFacts facts, List<Action> legal, PlayDecision selected) {
    if (view.role() == Role.UNDETERMINED
        || view.context().friendStatus() instanceof UnrevealedFriend
        || !(selected.action() instanceof StandardPlay low) || low.call()
        || low.card().points() != 0
        || view.contract().trump() == Trump.NO_TRUMP
        || view.contract().trump().matches(low.card().suit())) return selected;

    boolean reserveThreat = facts.board().opponentsCanReserveRemainder(view, selected.action());
    boolean uncertainControl = unresolvedControlCanTakeRetainedPoint(view, facts);
    if (!reserveThreat && !uncertainControl) return selected;
    return legal.stream()
        .filter(StandardPlay.class::isInstance).map(StandardPlay.class::cast)
        .filter(high -> !high.call() && high.card().suit() == low.card().suit())
        .filter(high -> high.card().points() > low.card().points())
        .filter(high -> !high.card().equals(Rules.mighty(view.contract().trump())))
        .filter(high -> !high.card().equals(Rules.gun(view.contract().trump())))
        .filter(high -> !facts.cards().isDesignatedFriendCard(high.card()))
        .filter(high -> facts.isSuitTop(high.card()))
        .filter(high -> view.trick().isEmpty() || facts.winningActions().contains(high))
        .filter(high -> !reserveThreat || facts.board().opponentsCanReserveRemainder(view, high))
        .min(Comparator.comparingInt(high -> high.card().rank().value()))
        .map(high -> new PlayDecision(high,
            reserveThreat
                ? "상대가 기루를 보존하면 이후 선을 모두 통제할 수 있어 지금 사이드 점수 확보를 시도합니다."
                : "남은 기루가 어느 팀에 있든 후속 통제 장수와 현재 득점을 비교해 지금 탑으로 승리를 시도합니다.",
            true))
        .orElse(selected);
  }

  private static boolean unresolvedControlCanTakeRetainedPoint(View view, PlayFacts facts) {
    int future = view.hand().size() - 1;
    if (future <= 0) return false;
    var trump = facts.cards().trumps();
    var mighty = Rules.mighty(view.contract().trump());
    if (!trump.own().isEmpty()
        || view.hand().stream().anyMatch(c -> c.equals(mighty) || c instanceof Joker)
        || facts.cards().outsideCards().contains(mighty)
        || facts.cards().outsideCards().contains(Joker.INSTANCE)) return false;
    // 한 통제 카드에는 분산/동시 소모가 없습니다. 그 장수로 남은 구를 덮을 때만
    // 위치 미확정을 이유로 점수 확보를 미루지 않습니다. 여러 기루를 한 사람에게
    // 몰아 주는 가정은 금지하고, 그 경우에는 위의 확정 장수 하한을 사용합니다.
    if (trump.outside().size() != 1 || trump.outside().size() < future) return false;
    var holders = facts.locations().possibleHolders(trump.outside().get(0));
    // 동료가 가진 경우에도 다음 구의 통제를 확보했으므로 지금 점수를 더할 수 있습니다.
    return !holders.isEmpty();
  }
}
