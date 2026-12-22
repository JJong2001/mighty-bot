package mighty.ai.play;

import java.util.HashSet;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.observation.View;
import mighty.model.StandardCard;

/** 조커 공격 가능성과 뒤자리의 점수 여유를 같은 기준으로 점수 지원에 반영합니다. */
public final class PointExposurePlan {

  private PointExposurePlan() {}

  public static boolean allows(View view, PlayFacts facts, Action candidate) {
    if (view.role() != Role.FRIEND
        || candidate.card().points() == 0
        || !facts.allyWinning()
        || !facts.currentWinner().orElseThrow().seat().equals(view.context().declarer())) {
      return true;
    }
    if (unsafeTrumpDonation(view, facts, candidate)) return false;

    var behind =
        new HashSet<>(
            facts.remainingSeats().stream().filter(seat -> !facts.teams().isAlly(seat)).toList());
    boolean jokerThreat =
        facts.cards().outsideCards().contains(mighty.model.Joker.INSTANCE)
            && mighty.game.rule.Rules.strength(mighty.model.Joker.INSTANCE, facts.conditions())
                > mighty.game.rule.Rules.strength(
                    facts.currentWinner().orElseThrow().action().card(), facts.conditions())
            && behind.stream()
                .anyMatch(
                    seat ->
                        facts
                            .locations()
                            .mayPlay(seat, mighty.model.Joker.INSTANCE, facts.conditions()));
    if (!jokerThreat
        || facts.board().planAfter(view, candidate).leadProspect()
            == BoardInference.LeadProspect.OWN_SIDE) return true;
    int remainingPoints = Math.max(0, behind.size() - 1);

    if (facts.trickPoints() + candidate.card().points() + remainingPoints <= 3) {
      return true;
    }
    // 물패로 따르거나 버릴 수 없으면 점수 상한을 강제로 지키지는 않습니다.
    return facts.passingActions(PlaySupport.ordinary(facts.legalActions(), view)).stream()
        .noneMatch(a -> a.card() instanceof StandardCard && a.card().points() == 0);
  }

  /**
   * F08: a void friend cannot turn a low declarer trump into a winner by
   * donating an off-suit honor. Preserve that point if an ordinary enemy
   * overtake remains possible and a legal nonpoint discard exists.
   */
  private static boolean unsafeTrumpDonation(View view, PlayFacts facts, Action candidate) {
    var trump = view.contract().trump();
    if (view.role() != Role.FRIEND || trump == mighty.model.Trump.NO_TRUMP
        || view.trick().isEmpty() || !(candidate.card() instanceof StandardCard side)
        || side.points() == 0 || trump.matches(side.suit())
        || side.equals(mighty.game.rule.Rules.mighty(trump))
        || !facts.allyWinning()
        || !view.trick().get(0).seat().equals(view.context().declarer())
        || !facts.currentWinner().orElseThrow().seat().equals(view.context().declarer())
        || !(facts.currentWinner().orElseThrow().action().card() instanceof StandardCard lead)
        || !trump.matches(lead.suit()) || !trump.matches(facts.conditions().leadSuit())
        || !facts.cards().trumps().own().isEmpty()) return false;
    // No guess about whether the declarer privately holds the high cards.
    // Require a public-compatible higher ordinary trump in a later enemy seat.
    boolean exposed = facts.cards().trumps().outside().stream()
        .filter(c -> c.rank().value() > lead.rank().value())
        .anyMatch(c -> facts.remainingSeats().stream()
            .filter(s -> !facts.teams().isAlly(s))
            .anyMatch(s -> facts.locations().mayPlay(s, c, facts.conditions())));
    return exposed && !safeWater(view, facts).isEmpty();
  }

  private static java.util.List<Action> safeWater(View view, PlayFacts facts) {
    return PlaySupport.ordinary(facts.legalActions(), view).stream()
        .filter(a -> a.card().points() == 0 && !facts.winningActions().contains(a))
        .filter(a -> a.card() instanceof StandardCard c && !view.contract().trump().matches(c.suit()))
        .toList();
  }

  /** Shared final safeguard: later control-preservation logic must not reintroduce the donation. */
  static PlayDecision protectUnsettledTrump(View view, PlayFacts facts, PlayDecision selected) {
    if (!unsafeTrumpDonation(view, facts, selected.action())) return selected;
    return safeWater(view, facts).stream()
        .min(java.util.Comparator.comparingInt(a -> facts.resources().preservationCost(a.card())))
        .map(a -> new PlayDecision(a,
            "F08: unresolved declarer trump; discard water rather than donate a side point.", true))
        .orElse(selected);
  }
}
