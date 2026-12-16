package mighty.ai.play;

import java.util.List;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.observation.View;
import mighty.model.StandardCard;
import mighty.model.Trump;

/**
 * 합법적인 제출 중 후속 구에 기루를 보존할 수 있는 선택을 추립니다.
 */
final class TrumpRetention {

  private TrumpRetention() {
  }

  static List<Action> withoutUndertrumps(View view, PlayFacts facts, List<Action> legal) {
    var trump = view.contract().trump();
    if (view.role() != Role.DECLARER || trump == Trump.NO_TRUMP || view.trick().isEmpty()
        || trump.matches(facts.conditions().leadSuit())
        || !(facts.currentWinner().orElseThrow().action().card() instanceof StandardCard winner)
        || !trump.matches(winner.suit())) {
      return legal;
    }
    var alternatives = legal.stream()
        .filter(a -> !(a.card() instanceof StandardCard card)
            || !trump.matches(card.suit()) || facts.winningActions().contains(a))
        .toList();
    return alternatives.isEmpty() ? legal : alternatives;
  }

  static List<Action> preserveTrumpUnderSecuredFriend(
      View view, PlayFacts facts, List<Action> legal) {
    var trump = view.contract().trump();
    if (view.role() != Role.DECLARER
        || trump == Trump.NO_TRUMP
        || view.trick().isEmpty()
        || trump.matches(facts.conditions().leadSuit())
        || !facts.allyWinning()) {
      return legal;
    }
    var withoutTrump =
        legal.stream()
            .filter(a -> !(a.card() instanceof StandardCard card) || !trump.matches(card.suit()))
            .toList();
    if (withoutTrump.size() == legal.size()
        || facts.passingActions(PlaySupport.ordinary(withoutTrump, view)).isEmpty()
        || !facts.isSecured(facts.currentWinner().orElseThrow())) {
      return legal;
    }
    // 프렌드의 확정 승구는 물패로 넘길 수 있으므로 점수·회수 비교에도 기루를 넘기지 않습니다.
    return withoutTrump;
  }
}
