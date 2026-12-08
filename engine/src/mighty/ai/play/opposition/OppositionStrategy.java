package mighty.ai.play.opposition;

import java.util.List;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.RoleStrategy;
import mighty.game.action.Action;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.StandardCard;
import mighty.model.Trump;

/** 야당의 선은 공격 문양, 후수는 압박·점수 확보·수비 보존을 책임집니다. */
public final class OppositionStrategy implements RoleStrategy {

  @Override
  public PlayDecision choose(View view, PlayFacts facts, List<Action> legal) {
    return view.trick().isEmpty()
        ? OppositionLeadStrategy.choose(view, facts, legal)
        : OppositionFollowStrategy.choose(view, facts, legal);
  }

  /** 주공의 마이티에 지는 기루는 다른 문양으로 흘릴 수 있을 때 수비에 남깁니다. */
  public static List<Action> followCandidates(View view, PlayFacts facts, List<Action> legal) {
    var trump = view.contract().trump();
    var winner = facts.currentWinner().orElseThrow();
    var declarer = view.context().declarer();
    if (trump == Trump.NO_TRUMP || trump.matches(facts.conditions().leadSuit())
        || !winner.seat().equals(declarer) || !winner.action().card().equals(Rules.mighty(trump))) {
      return legal;
    }
    var withoutTrump = legal.stream().filter(action ->
        !(action.card() instanceof StandardCard card) || !trump.matches(card.suit())).toList();
    var sideDiscards = withoutTrump.stream()
        .filter(action -> action.card() instanceof StandardCard).toList();
    if (withoutTrump.size() == legal.size() || sideDiscards.isEmpty()) return legal;
    if (sideDiscards.stream().anyMatch(action -> action.card().points() == 0)) return withoutTrump;

    // 점수를 흘려야 할 때는 낮은 간과 주공을 넘는 기루를 함께 남길 수 있을 때만 적용합니다.
    var trumps = facts.cards().trumps();
    if (trumps.own().size() < 2) return legal;
    boolean coversDeclarer = trumps.own().stream().anyMatch(held ->
        trumps.outside().stream()
            .filter(outside -> outside.rank().value() > held.rank().value())
            .noneMatch(outside -> facts.locations().possibleHolders(outside).contains(declarer)));
    return coversDeclarer ? withoutTrump : legal;
  }
  /** 공통 자원·서열 보정 뒤에 다음 구의 자리 이점을 한 번 비교합니다. */
  public static PlayDecision refine(
      View view, PlayFacts facts, List<Action> legal, PlayDecision decision) {
    return OppositionNextPosition.prefer(view, facts, legal, decision);
  }
}
