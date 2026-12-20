package mighty.ai.play.declarer;

import java.util.Comparator;
import java.util.Optional;
import mighty.ai.play.*;
import mighty.game.action.Action;
import mighty.model.StandardCard;

/**
 * 지금 버릴 손실과 나중에 직접 맞으러 나갈 손실을 비교합니다. 특정 점수 숫자에 묶지 않습니다.
 */
final class DeclarerShedding {

  private DeclarerShedding() {
  }

  static Optional<PlayDecision> preventLargeLoss(DeclarerPosition position) {
    var facts = position.facts();
    var view = position.view();
    if (facts.allyWinning()) {
      return Optional.empty();
    }
    int points = facts.trickPoints();
    int behind =
        (int) facts.remainingSeats().stream().filter(seat -> !facts.teams().isAlly(seat)).count();
    boolean friendLedPoint =
        facts.teams().isAlly(view.trick().get(0).seat())
            && view.trick().get(0).action().card().points() > 0;
    if (points < 2 && !(friendLedPoint && points + behind >= 3)) {
      return Optional.empty();
    }
    if (behind == 0 && !friendLedPoint && points < 3) {
      return Optional.empty();
    }
    var safe =
        facts.winningActions().stream()
            .filter(position.legal()::contains)
            .filter(
                action ->
                    facts.isSecured(new mighty.game.trick.PublicPlay(view.self(), action))
                        || action.card() instanceof StandardCard card
                        && card.suit() == facts.conditions().leadSuit()
                        && facts.isSuitTop(card))
            .toList();
    return safe.isEmpty()
        ? Optional.empty()
        : Optional.of(
            new PlayDecision(
                SpecialCardPlan.recoveryFirst(safe, view, facts),
                "점수가 더 모이기 전에 확보할 수 있는 구를 잡습니다."));
  }

  static Optional<PlayDecision> choose(DeclarerPosition position) {
    var view = position.view();
    var facts = position.facts();
    if (facts.allyWinning() || view.contract().trump().matches(facts.conditions().leadSuit())) {
      return Optional.empty();
    }
    var plan = new DeclarerPlan(position);
    var water = plan.water();
    var trump = view.contract().trump();
    if (facts.remainingSeats().isEmpty()
        && facts.currentWinner().orElseThrow().action().card() instanceof StandardCard winner
        && trump.matches(winner.suit())
        && position.trumps().stream().anyMatch(facts.winningActions()::contains)) {
      // 마지막 자리에서는 이번 구 실점이 확정된다. 물패 처리 기회가 부족할 때만 흘린다.
      var disposable = position.ordinary().stream()
          .filter(a -> a.card().points() == 0 && water.contains(a.card())).toList();
      if (disposable.size() > 1 && facts.trickPoints() <= plan.lossAllowance()) {
        return Optional.of(new PlayDecision(PlaySupport.cheapest(disposable, view),
            "실점 여유 안에서 물패를 줄이고 다음 간에 쓸 기루를 남깁니다."));
      }
      return plan.follow();
    }
    int points = facts.trickPoints();
    var leadSuit = facts.conditions().leadSuit();
    long outsideSuit = facts.cards().outsideCount(leadSuit);
    long outsidePoints =
        facts.cards().outsideCards().stream()
            .filter(
                c -> c instanceof StandardCard card && card.suit() == leadSuit && c.points() > 0)
            .count();
    long possibleFollowers =
        view.context().playOrder().seats().stream()
            .filter(s -> !s.equals(view.self()))
            .filter(s -> !facts.cards().isVoid(s, leadSuit))
            .count();
    double followShare = Math.min(1.0, (double) outsideSuit / Math.max(1, possibleFollowers));
    double suitPointShare = (double) outsidePoints / Math.max(1, outsideSuit);
    // 뒤의 손패는 모르므로 공개 잔여 문양·점수 비율로 추정합니다. 알려진 무문양은 최대 한 점 위험입니다.
    double behind =
        facts.remainingSeats().stream()
            .filter(s -> !facts.teams().isAlly(s))
            .mapToDouble(
                s ->
                    facts.cards().isVoid(s, leadSuit)
                        ? 1.0
                        : followShare * suitPointShare + (1.0 - followShare))
            .sum();
    int specialLosses =
        (facts.cards().outsideCards().contains(mighty.model.Joker.INSTANCE) ? 1 : 0)
            + (facts
            .cards()
            .outsideCards()
            .contains(mighty.game.rule.Rules.mighty(view.contract().trump()))
            ? 1
            : 0);
    var resources = facts.resources();
    var shed =
        position.ordinary().stream()
            .filter(a -> water.contains(a.card()))
            .filter(a -> ((StandardCard) a.card()).suit() != facts.conditions().leadSuit())
            .filter(
                a -> {
                  if (points == 0 && behind == 0) {
                    return true;
                  }
                  double loss = points + a.card().points() + behind;
                  if (a.card().points() == 0 && !plan.developments().isEmpty()) {
                    return false;
                  }
                  if (a.card().points() == 0) {
                    double budget =
                        plan.remainingMastersAfter(a.card())
                            ? plan.lossAllowance()
                            : plan.lossAllowance() / Math.max(1, water.size() + specialLosses);
                    return loss <= budget;
                  }
                  return points < 2
                      && loss < a.card().points() + 3
                      && (!plan.remainingMastersAfter(a.card()) || loss <= plan.lossAllowance());
                })
            .min(
                Comparator.<Action>comparingDouble(
                        a -> points + a.card().points() + behind + resources.forcedPointExposure(a))
                    .thenComparingInt(a -> resources.controlLoss(a))
                    .thenComparingInt(a -> -a.card().points())
                    .thenComparingInt(a -> -((StandardCard) a.card()).rank().value()));
    if (shed.isPresent()
        && shed.get().card().points() > 0
        && view.trick().size() == 1
        && points > 0
        && behind > 0
        && plan.lossAllowance() >= 0
        && points + shed.get().card().points() > plan.lossAllowance()) {
      // 이미 보이는 실점만으로 여유를 넘기면 점수를 쓰지 않는 최저 간을 먼저 비교합니다.
      var lowRuffs =
          position.trumps().stream()
              .filter(action -> action.card().points() == 0)
              .filter(facts.winningActions()::contains)
              .toList();
      if (!lowRuffs.isEmpty()) {
        return Optional.of(
            new PlayDecision(
                PlaySupport.cheapest(lowRuffs, view), "점수를 얹어 흘리면 실점 여유를 넘어 낮은 기루로 간을 칩니다."));
      }
    }
    var sideRuff = shed.flatMap(action -> ruffToDevelopSide(position, plan, action));
    if (sideRuff.isPresent()) {
      return sideRuff;
    }
    if (shed.isPresent() && shed.get().card() instanceof StandardCard point
        && point.points() > 0 && position.trumps().size() == 1
        && !facts.allyWinning() && !facts.winningActions().isEmpty()) {
      var alternative = position.inSuit(point.suit()).stream()
          .filter(a -> a.card().points() == 0 && water.contains(a.card()))
          .filter(a -> resources.controlLoss(a) <= resources.controlLoss(shed.get()))
          .filter(a -> resources.forcedPointExposure(a) <= resources.forcedPointExposure(shed.get()))
          .findFirst();
      if (alternative.isPresent())
        return Optional.of(new PlayDecision(alternative.get(),
            "마지막 기루를 남기며 같은 문양의 물패로 당장의 실점을 줄입니다.", true));
    }
    return shed.map(
        a ->
            new PlayDecision(
                a,
                "현재 자기 카드까지 손실 "
                    + (points + a.card().points())
                    + "점과 뒤의 점수 위험을 추정해 나중의 집중 실점과 기루 소모를 줄입니다."));
  }

  private static Optional<PlayDecision> ruffToDevelopSide(
      DeclarerPosition position, DeclarerPlan plan, Action discard) {
    var view = position.view();
    var facts = position.facts();
    int allowance = plan.lossAllowance();
    if (view.trick().size() != 1
        || facts.trickPoints() == 0
        || discard.card().points() == 0
        || allowance < 0) {
      return Optional.empty();
    }
    var candidates =
        position.trumps().stream()
            .filter(action -> action.card().points() == 0)
            .filter(facts.winningActions()::contains)
            .toList();
    if (candidates.isEmpty()) {
      return Optional.empty();
    }
    var discardPlan = facts.board().planAfter(view, discard).declarerRuffOutlook();
    if (discardPlan.isEmpty() || discardPlan.get().pointExposure().isEmpty()) {
      return Optional.empty();
    }
    int shedExposure = discardPlan.get().pointExposure().getAsInt();
    if (shedExposure <= allowance) {
      return Optional.empty();
    }
    var ruff = PlaySupport.cheapest(candidates, view);
    var ruffPlan = facts.board().planAfter(view, ruff).declarerRuffOutlook();
    if (ruffPlan.isEmpty()
        || ruffPlan.get().pointExposure().isEmpty()
        || ruffPlan.get().pointExposure().getAsInt() > allowance
        || ruffPlan.get().trumpReserve() <= 0
        || !ruffPlan.get().promotableSidePoints().contains(discard.card())) {
      return Optional.empty();
    }
    return Optional.of(
        new PlayDecision(
            ruff,
            "낮은 기루로 실점 위험을 "
                + shedExposure
                + "점에서 "
                + ruffPlan.get().pointExposure().getAsInt()
                + "점으로 줄이고 다시 돌릴 부기루 점수를 남깁니다."));
  }
}
