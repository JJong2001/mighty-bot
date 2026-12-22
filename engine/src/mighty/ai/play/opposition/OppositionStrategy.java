package mighty.ai.play.opposition;

import java.util.List;
import java.util.Optional;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.RoleStrategy;
import mighty.game.action.Action;
import mighty.game.action.JokerLead;
import mighty.game.friend.CardFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.Joker;
import mighty.model.Rank;
import mighty.model.StandardCard;
import mighty.model.Trump;

/**
 * 야당의 선은 공격 문양, 후수는 압박·점수 확보·수비 보존을 책임집니다.
 */
public final class OppositionStrategy implements RoleStrategy {

  @Override
  public PlayDecision choose(View view, PlayFacts facts, List<Action> legal) {
    return choose(view, facts, legal, true);
  }

  // Keep preparation and bidding rollouts on their unchanged comparison policy.
  public PlayDecision choose(View view, PlayFacts facts, List<Action> legal, boolean planAttack) {
    return view.trick().isEmpty()
        ? OppositionLeadStrategy.choose(view, facts, legal, planAttack)
        : OppositionFollowStrategy.choose(view, facts, legal, planAttack);
  }

  /** Capturing the setting point now outranks preserving even a connected top-card guard.
   * Only use established public teams and a trick that no remaining government player can win. */
  public static Optional<PlayDecision> guaranteedSetPoint(View view, PlayFacts facts) {
    if (view.role() != mighty.game.Role.OPPOSITION || view.trick().isEmpty()
        || !(view.context().friendStatus() instanceof mighty.game.friend.NoFriend
            || view.context().friendStatus() instanceof mighty.game.friend.RevealedFriend)
        || !facts.allyWinning()) return Optional.empty();
    int captured = view.context().history().stream()
        .filter(t -> facts.teams().isAlly(t.winner())).mapToInt(t -> t.points()).sum();
    int needed = 21 - view.contract().points() - captured - facts.trickPoints();
    if (needed != 1) return Optional.empty();
    var winner = facts.currentWinner().orElseThrow();
    return mighty.ai.play.PlaySupport.ordinary(facts.legalActions(), view).stream()
        .filter(a -> a.card().points() >= needed)
        .filter(a -> {
          var after = facts.winningActions().contains(a)
              ? new mighty.game.trick.PublicPlay(view.self(), a) : winner;
          int strength = Rules.strength(after.action().card(), facts.conditions());
          return facts.remainingSeats().stream().filter(seat -> !facts.teams().isAlly(seat))
              .noneMatch(seat -> facts.cards().outsideCards().stream().anyMatch(card ->
                  Rules.strength(card, facts.conditions()) > strength
                      && facts.locations().mayPlay(seat, card, facts.conditions())));
        })
        .min(java.util.Comparator.<Action>comparingInt(a -> facts.resources().preservationCost(a.card()))
            .thenComparingInt(a -> mighty.ai.play.PlaySupport.cost(a, view)))
        .map(a -> new PlayDecision(a, "지금 점수를 실으면 공약 실패가 확정되므로 이후 승구 보존보다 우선합니다.", true));
  }
  public static Optional<PlayDecision> lastJokerCapture(
      View view, PlayFacts facts, List<Action> legal) {
    return OppositionJokerPressure.lastCapture(view, facts, legal);
  }

  public static Optional<PlayDecision> securedTrumpJokerFollow(
      View view, PlayFacts facts, List<Action> legal) {
    return OppositionTrumpJokerFollow.choose(view, facts, legal);
  }

  /**
   * 주공의 마이티에 지는 기루는 다른 문양으로 흘릴 수 있을 때 수비에 남깁니다.
   */
  public static List<Action> followCandidates(View view, PlayFacts facts, List<Action> legal) {
    var trump = view.contract().trump();
    var winner = facts.currentWinner().orElseThrow();
    var mighty = Rules.mighty(trump);
    // 마이티가 뒤에 있을 자리가 둘 이상이면 비점수 간으로 지원을 요구한다.
    // 뒤가 짧으면 짧은 기루 A로 점수를 챙긴다.
    if (trump != Trump.NO_TRUMP && view.trickNumber().isFirst()
        && !trump.matches(facts.conditions().leadSuit())
        && winner.seat().equals(view.context().declarer())
        && view.friendSelection().equals(new CardFriend(mighty))
        && view.context().friendStatus() instanceof UnrevealedFriend
        && facts.cards().trumps().own().size() == 2
        && legal.stream().anyMatch(a -> a.card() instanceof StandardCard c
            && trump.matches(c.suit()) && c.rank() == Rank.ACE)) {
      var low = facts.winningActions().stream().filter(legal::contains)
          .filter(a -> a.card() instanceof StandardCard c && trump.matches(c.suit())
              && c.points() == 0).toList();
      if (!low.isEmpty()) {
        if (facts.remainingSeats().size() >= 2) return low;
        return legal.stream().filter(a -> a.card() instanceof StandardCard c
            && trump.matches(c.suit()) && c.rank() == Rank.ACE).toList();
      }
    }
    if (trump == Trump.NO_TRUMP && view.hand().contains(mighty)
        && view.friendSelection().equals(new CardFriend(Joker.INSTANCE))
        && winner.seat().equals(view.context().declarer())
        && view.trick().get(0).seat().equals(winner.seat())
        && facts.conditions().leadSuit() == mighty.suit()) {
      var capture = legal.stream().filter(a -> a.card().equals(mighty)).toList();
      var covers = legal.stream().filter(a -> a.card() instanceof StandardCard c
          && c.suit() == mighty.suit() && !c.equals(mighty)
          && c.points() == 0 && !facts.winningActions().contains(a)).toList();
      if (!capture.isEmpty() && !covers.isEmpty()) {
        int secured = facts.trickPoints() + mighty.points();
        int needed = ContractFailurePressure.pointsToDefeat(view, facts);
        // 지금 공약을 깨거나 마이티와 선출 외에 추가 점수가 실렸으면 확보한다.
        // 같은 점수를 일반 카드로 안전하게 가져갈 수 있으면 특수카드를 강제하지 않는다.
        boolean ordinaryCapture = facts.winningActions().stream().filter(legal::contains)
            .anyMatch(a -> !a.card().equals(mighty) && a.card().points() >= mighty.points()
                && facts.isSecured(new mighty.game.trick.PublicPlay(view.self(), a)));
        if (ordinaryCapture) {
          return legal;
        }
        if (secured >= needed || (secured >= 3 && covers.size() <
            facts.locations().countRange(winner.seat(), mighty.suit()).maximum())) {
          return capture;
        }
        if (secured < 3 && facts.winningActions().stream()
            .noneMatch(a -> !a.card().equals(mighty))) {
          return covers;
        }
      }
    }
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
    var aceReserve = reserveAceOverAlliedRuff(view, facts, legal);
    var reserved = reserveLosingTrumpUnderSecuredAlliedRuff(view, facts, aceReserve);
    if (reserved.size() != legal.size()) return reserved;
    var declarer = view.context().declarer();
    if (trump == Trump.NO_TRUMP || trump.matches(facts.conditions().leadSuit())
        || !winner.seat().equals(declarer) || !winner.action().card().equals(Rules.mighty(trump))) {
      return legal;
    }
    var withoutTrump = legal.stream().filter(action ->
        !(action.card() instanceof StandardCard card) || !trump.matches(card.suit())).toList();
    var sideDiscards = withoutTrump.stream()
        .filter(action -> action.card() instanceof StandardCard).toList();
    if (withoutTrump.size() == legal.size() || sideDiscards.isEmpty()) {
      return legal;
    }
    if (sideDiscards.stream().anyMatch(action -> action.card().points() == 0)) {
      return withoutTrump;
    }

    // 점수를 흘려야 할 때는 낮은 간과 주공을 넘는 기루를 함께 남길 수 있을 때만 적용합니다.
    var trumps = facts.cards().trumps();
    if (trumps.own().size() < 2) {
      return legal;
    }
    boolean coversDeclarer = trumps.own().stream().anyMatch(held ->
        trumps.outside().stream()
            .filter(outside -> outside.rank().value() > held.rank().value())
            .noneMatch(outside -> facts.locations().possibleHolders(outside).contains(declarer)));
    return coversDeclarer ? withoutTrump : legal;
  }

  private static List<Action> reserveLosingTrumpUnderSecuredAlliedRuff(
      View view, PlayFacts facts, List<Action> legal) {
    var trump = view.contract().trump();
    if (view.trickNumber().isLast() || !facts.allyRuffWinning()
        || !facts.isSecured(facts.currentWinner().orElseThrow())) return legal;
    var ordinary = mighty.ai.play.PlaySupport.ordinary(legal, view);
    // Keep point support and winning overruffs available; only a wasted trump is removed.
    boolean freeDiscard = ordinary.stream().anyMatch(action ->
        action instanceof mighty.game.action.StandardPlay play && !play.call()
            && play.card().points() == 0 && !trump.matches(play.card().suit())
            && !play.card().equals(Rules.gun(trump)) && !facts.isSuitTop(play.card()));
    if (!freeDiscard) return legal;
    return legal.stream().filter(action ->
        !(action.card() instanceof StandardCard card) || !trump.matches(card.suit())
            || card.points() != 0 || card.equals(Rules.mighty(trump))
            || facts.winningActions().contains(action)).toList();
  }

  private static List<Action> reserveAceOverAlliedRuff(
      View view, PlayFacts facts, List<Action> legal) {
    var trump = view.contract().trump();
    var lead = view.trick().get(0);
    if (trump == Trump.NO_TRUMP || view.trickNumber().isLast() || facts.trickPoints() != 0
        || trump.matches(facts.conditions().leadSuit())
        || !lead.seat().equals(view.context().declarer())
        || !(lead.action() instanceof mighty.game.action.StandardPlay opening)
        || opening.card().points() != 0 || !facts.allyRuffWinning()
        || view.context().friendStatus() instanceof UnrevealedFriend) {
      return legal;
    }

    var own = mighty.ai.play.PlaySupport.ordinary(legal, view);
    var ace = own.stream().filter(action -> action.card() instanceof StandardCard card
        && trump.matches(card.suit()) && card.rank() == Rank.ACE).findFirst();
    var low = own.stream().filter(action -> action.card() instanceof StandardCard card
        && trump.matches(card.suit()) && card.points() == 0).toList();
    if (ace.isEmpty() || low.isEmpty()) {
      return legal;
    }

    var aceOutcome = facts.board().planAfter(view, ace.get());
    if (aceOutcome.leadProspect() == mighty.ai.play.BoardInference.LeadProspect.OWN_SIDE
        && (ContractFailurePressure.pointsToDefeat(view, facts) == 1
        || low.stream().noneMatch(action -> facts.board().planAfter(view, action).leadProspect()
        == mighty.ai.play.BoardInference.LeadProspect.OWN_SIDE))) {
      // A가 실패를 확정하거나 뒤 여당의 역간을 실제로 차단하는 후보라면 비교에 남깁니다.
      return legal;
    }
    return legal.stream().filter(action -> !action.equals(ace.get())).toList();
  }

  /**
   * 야당 조커의 승구에 주공의 다음 기루를 잡을 A까지 지원하지 않습니다.
   */
  private static List<Action> preserveTrumpAceUnderJoker(
      View view, PlayFacts facts, List<Action> legal) {
    var trumps = facts.cards().trumps();
    if (trumps.own().size() < 2) {
      return legal;
    }
    var ace = trumps.own().stream().filter(card -> card.rank() == Rank.ACE).findFirst();
    if (ace.isEmpty()) {
      return legal;
    }

    var withoutAce = legal.stream().filter(action -> !action.card().equals(ace.get())).toList();
    if (withoutAce.isEmpty() || withoutAce.size() == legal.size()) {
      return legal;
    }
    var declarer = view.context().declarer();
    if (trumps.outside().stream().noneMatch(
        card -> facts.locations().possibleHolders(card).contains(declarer))) {
      return legal;
    }

    // A 한 점이 공약을 바로 깨는 유일한 수는 지금 확보합니다.
    boolean onlyPoint = withoutAce.stream().noneMatch(action -> action.card().points() > 0);
    if (onlyPoint && !(view.context().friendStatus() instanceof UnrevealedFriend)
        && ContractFailurePressure.pointsToDefeat(view, facts) == facts.trickPoints() + 1) {
      return legal;
    }
    return withoutAce;
  }

  /**
   * 공통 자원·서열 보정 뒤에 다음 구의 자리 이점을 한 번 비교합니다.
   */
  public static PlayDecision refine(
      View view, PlayFacts facts, List<Action> legal, PlayDecision decision) {
    return OppositionNextPosition.prefer(view, facts, legal, decision);
  }
}
