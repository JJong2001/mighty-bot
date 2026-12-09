package mighty.ai.play.opposition;

import java.util.List;
import java.util.Optional;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.RoleStrategy;
import mighty.game.action.Action;
import mighty.game.action.JokerLead;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.Joker;
import mighty.model.Rank;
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

  public static Optional<PlayDecision> securedTrumpJokerFollow(
      View view, PlayFacts facts, List<Action> legal) {
    return OppositionTrumpJokerFollow.choose(view, facts, legal);
  }
  /** 주공의 마이티에 지는 기루는 다른 문양으로 흘릴 수 있을 때 수비에 남깁니다. */
  public static List<Action> followCandidates(View view, PlayFacts facts, List<Action> legal) {
    var trump = view.contract().trump();
    var winner = facts.currentWinner().orElseThrow();
    if (trump != Trump.NO_TRUMP
        && winner.action().card() instanceof Joker
        && facts.allyWinning() && facts.isSecured(winner)) {
      if (winner.action() instanceof JokerLead lead && trump.matches(lead.declaredSuit())) {
        boolean lowerTrumpLegal = legal.stream().anyMatch(action ->
            action.card() instanceof StandardCard card && trump.matches(card.suit())
                && card.rank() != Rank.ACE);
        if (lowerTrumpLegal) {
          return legal.stream().filter(action -> !(action.card() instanceof StandardCard card)
              || !trump.matches(card.suit()) || card.rank() != Rank.ACE).toList();
        }
        return legal;
      }
      return preserveTrumpAceUnderJoker(view, facts, legal);
    }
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

  /** 야당 조커의 승구에 주공의 다음 기루를 잡을 A까지 지원하지 않습니다. */
  private static List<Action> preserveTrumpAceUnderJoker(
      View view, PlayFacts facts, List<Action> legal) {
    var trumps = facts.cards().trumps();
    if (trumps.own().size() < 2) return legal;
    var ace = trumps.own().stream().filter(card -> card.rank() == Rank.ACE).findFirst();
    if (ace.isEmpty()) return legal;

    var withoutAce = legal.stream().filter(action -> !action.card().equals(ace.get())).toList();
    if (withoutAce.isEmpty() || withoutAce.size() == legal.size()) return legal;
    var declarer = view.context().declarer();
    if (trumps.outside().stream().noneMatch(
        card -> facts.locations().possibleHolders(card).contains(declarer))) return legal;

    // A 한 점이 공약을 바로 깨는 유일한 수는 지금 확보합니다.
    boolean onlyPoint = withoutAce.stream().noneMatch(action -> action.card().points() > 0);
    if (onlyPoint && !(view.context().friendStatus() instanceof UnrevealedFriend)
        && ContractFailurePressure.pointsToDefeat(view, facts) == facts.trickPoints() + 1) {
      return legal;
    }
    return withoutAce;
  }
  /** 공통 자원·서열 보정 뒤에 다음 구의 자리 이점을 한 번 비교합니다. */
  public static PlayDecision refine(
      View view, PlayFacts facts, List<Action> legal, PlayDecision decision) {
    return OppositionNextPosition.prefer(view, facts, legal, decision);
  }
}
