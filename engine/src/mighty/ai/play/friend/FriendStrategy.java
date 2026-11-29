package mighty.ai.play.friend;

import java.util.List;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.RoleStrategy;
import mighty.game.action.Action;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.Trump;

/** 프렌드의 선은 반환, 후수는 주공 요청과 승리 지원을 책임집니다. */
public final class FriendStrategy implements RoleStrategy {

  /** 조커 선언을 포함한 공통 선출 경로에서도 반환 중단을 유지합니다. */
  public static List<Action> leadCandidates(View view, PlayFacts facts, List<Action> legal) {
    if (view.contract().trump() == Trump.NO_TRUMP || FriendReturnPlan.trumpReturn(view, facts).continues()) {
      return legal;
    }
    var sides = legal.stream()
        .filter(action -> !view.contract().trump().matches(
            Rules.conditionsFor(view.contract().trump(), view.trickNumber(), action).leadSuit()))
        .toList();
    return sides.isEmpty() ? legal : sides;
  }

  @Override
  public PlayDecision choose(View view, PlayFacts facts, List<Action> legal) {
    return view.trick().isEmpty()
        ? FriendLeadStrategy.choose(view, facts, legal)
        : FriendFollowStrategy.choose(view, facts, legal);
  }
}
