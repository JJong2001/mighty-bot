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
    if (trump == Trump.NO_TRUMP || view.trick().isEmpty()
        || trump.matches(facts.conditions().leadSuit())
        || !(facts.currentWinner().orElseThrow().action().card() instanceof StandardCard winner)
        || !trump.matches(winner.suit())) {
      return legal;
    }
    var alternatives = legal.stream()
        .filter(a -> !(a.card() instanceof StandardCard card)
            || !trump.matches(card.suit()) || facts.winningActions().contains(a))
        .toList();
    if (alternatives.isEmpty() || alternatives.size() == legal.size()) {
      return legal;
    }
    if (view.role() == Role.DECLARER) {
      return alternatives;
    }
    if (facts.allyWinning()) {
      return legal;
    }
    var trumps = facts.cards().trumps();
    if (view.role() == Role.OPPOSITION) {
      if (trumps.own().size() != 1 || trumps.own().get(0).points() != 0
          || !hasSidePoint(view, facts, false)) {
        return alternatives;
      }
      var top = trumps.outside().stream()
          .max(java.util.Comparator.comparingInt(c -> c.rank().value()));
      if (top.isEmpty()) {
        return alternatives;
      }
      double allied = trumps.ownerProbabilities(top.get(), facts).entrySet().stream()
          .filter(e -> facts.teams().isLikelyAlly(e.getKey()))
          .mapToDouble(java.util.Map.Entry::getValue).sum();
      return allied > 0.5 ? legal : alternatives;
    }
    if (view.role() != Role.FRIEND) {
      return legal;
    }
    var declarer = view.context().declarer();
    if (alternatives.stream().anyMatch(a -> a.card().points() == 0)
        || !hasSidePoint(view, facts, true)
        || facts.locations().countRange(declarer, winner.suit()).maximum() == 0) {
      return alternatives;
    }
    return legal.stream().filter(a -> alternatives.contains(a) || a.card().points() == 0).toList();
  }

  private static boolean hasSidePoint(View view, PlayFacts facts, boolean needsRuff) {
    return view.hand().stream().anyMatch(c -> c instanceof StandardCard card
        && card.points() > 0 && !view.contract().trump().matches(card.suit())
        && !card.equals(mighty.game.rule.Rules.mighty(view.contract().trump()))
        && (!needsRuff || facts.cards().isVoid(view.context().declarer(), card.suit())));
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
