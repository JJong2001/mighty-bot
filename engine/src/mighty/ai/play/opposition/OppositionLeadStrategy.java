package mighty.ai.play.opposition;

import mighty.game.friend.CardFriend;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.ai.play.CardLocationInference;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.PlaySupport;
import mighty.ai.play.TrickContinuation;
import mighty.ai.play.TrumpControl;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.StandardCard;
import mighty.model.Trump;

/** 야당의 기루 리드는 주공의 마지막 기루를 이겨 빼는 공개 근거가 있을 때만 선택합니다. */
final class OppositionLeadStrategy {

  private static final int POINT_LOAD_FOR_PRESSURE = 3;

  private OppositionLeadStrategy() {}

  static PlayDecision choose(View view, PlayFacts facts, List<Action> legal, boolean planAttack) {
    if (planAttack) {
      var set = OppositionAttackPlan.secureSet(view, facts, legal);
      if (set.isPresent()) return set.get();
    }
    var call = mighty.ai.play.JokerCallPlan.call(view, facts, legal);
    if (call.isPresent()) {
      var outlook = mighty.ai.play.JokerCallPlan.outlook(view, facts, call.get());
      return new PlayDecision(
          call.get(),
          outlook.establishesDefense()
              ? "조커를 제거한 뒤 남는 일반 기루 수비를 확립하도록 콜합니다."
              : view.contract().trump() == mighty.model.Trump.NO_TRUMP
                  ? "노기루 운영 전제와 공개 위치 근거를 바탕으로 상대 조커를 압박합니다."
                  : outlook.enemyJokerSupported()
                      ? "공개 위치 추론이 여당 조커를 지지해 콜합니다."
                      : outlook.concedesLead()
                          ? "조커를 제거해 남은 점수 기루의 간 기회를 살립니다."
                          : "콜을 내도 선을 지킬 수 있어 조커를 압박합니다.");
    }
    TrumpControl trumps = new TrumpControl(view, facts);
    var stripping = planAttack ? trumps.oppositionSweep(legal)
        : legal.stream().filter(trumps::canStripDeclarerForTrial)
            .max(Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()));
    if (stripping.isPresent()) {
      return new PlayDecision(stripping.get(), "공개 위치·장수 제약이 주공 쪽 잔여 기루를 지지해 일반 탑으로 제거합니다.");
    }
    var trumpCall = OppositionTrumpCall.choose(view, facts, legal);
    if (trumpCall.isPresent()) {
      return new PlayDecision(trumpCall.get(), "조커 기루컴으로 주공을 탈기시키거나 남은 점수 기루를 끌어냅니다.");
    }
    List<Action> side =
        legal.stream()
            .filter(
                action ->
                    !view.contract()
                        .trump()
                        .matches(
                            Rules.conditionsFor(view.contract().trump(), view.trickNumber(), action)
                                .leadSuit()))
            .toList();
    if (side.isEmpty()) {
      return new PlayDecision(PlaySupport.cheapest(legal, view), "다른 문양의 합법 리드가 없어 강제로 기루를 냅니다.");
    }
    if (view.contract().trump() == Trump.NO_TRUMP) {
      var voidAttack = attackNoTrumpVoid(view, facts, PlaySupport.ordinary(side, view));
      if (voidAttack.isPresent()) {
        return voidAttack.get();
      }
      var primary = mighty.ai.play.FriendSupportIntent.disclosedPrimary(view);
      if (primary.isPresent()) {
        var alternatives =
            PlaySupport.ordinary(side, view).stream()
                .filter(
                    a ->
                        a.card().equals(Rules.mighty(view.contract().trump()))
                            || Rules.conditionsFor(view.contract().trump(), view.trickNumber(), a)
                                    .leadSuit()
                                != primary.get())
                .toList();
        if (!alternatives.isEmpty()) {
          side = alternatives;
        }
      }
    }
    List<Action> ordinary = PlaySupport.ordinary(side, view);
    var failurePressure = ContractFailurePressure.lead(view, facts, ordinary);
    if (failurePressure.isPresent()) {
      return failurePressure.get();
    }
    var pressure = new DeclarerPressure(view, facts);
    int pointLoad = view.hand().stream().mapToInt(card -> card.points()).sum();
    var continuation = new TrickContinuation(view, facts);
    var afterJoker = pressureDeclarerAfterTrumpJoker(view, facts, ordinary, continuation);
    if (afterJoker.isPresent()) return afterJoker.get();
    var openingRuff = openingSuitRuff(view, facts, ordinary, continuation);
    if (openingRuff.isPresent()) {
      return openingRuff.get();
    }
    if (planAttack) {
      var ruffAttack = OppositionAttackPlan.repeatVoid(view, facts, ordinary);
      if (ruffAttack.isPresent()) return ruffAttack.get();
      var transfer = OppositionAttackPlan.handoffLead(view, facts, ordinary, continuation);
      if (transfer.isPresent()) return transfer.get();
    }
    var pointLead = leadPointPressure(view, facts, ordinary, pressure, pointLoad);
    var supported =
        ordinary.stream()
            .filter(a -> !((StandardPlay) a).call())
            .filter(a -> continuation.alliedLeadAfter(a).isPresent())
            .filter(
                a -> {
                  var card = (StandardCard) a.card();
                  // 주공의 운영 문양에 남은 한 점은 추정 간만으로 미리 내주지 않습니다.
                  return card.points() == 0
                      || pointLoad > card.points()
                      || !pressure.operating(card.suit())
                      || facts.isMasterLead(a);
                })
            .min(
                Comparator.comparingInt(
                        (Action a) ->
                            continuation.alliedLeadAfter(a).orElseThrow().counterRisk() ? 1 : 0)
                    .thenComparingInt(a -> a.card().points())
                    .thenComparingInt(a -> ((StandardCard) a.card()).rank().value()));
    if (pointLead.isPresent()
        && !preferAlliedRuffToPointLead(view, continuation, supported, pointLead.get())) {
      return new PlayDecision(
          pointLead.get(), "수비에 필요 없는 점수가 많이 남아 한 점을 먼저 걸고 주공의 흘리기와 간 선택을 압박합니다.");
    }
    if (supported.isPresent()) {
      return new PlayDecision(
          supported.get(), "공개된 문양 구성과 장수 범위에서 동료의 간 또는 일반 탑 승리를 연결하는 문양으로 공격합니다.");
    }
    var development = DevelopmentAttack.choose(view, facts, ordinary);
    if (development.isPresent()) {
      return development.get();
    }
    List<Action> masters =
        ordinary.stream()
            .filter(facts::isMasterLead)
            .filter(a -> !pressure.defense((StandardCard) a.card()))
            .toList();
    if (!masters.isEmpty()) {
      return new PlayDecision(PlaySupport.highest(masters), "기루를 빼지 않고 사이드 승리 카드로 공격합니다.");
    }
    var attacking =
        ordinary.stream()
            .filter(a -> !pressure.operating(((StandardCard) a.card()).suit()))
            .toList();
    if (attacking.isEmpty()) {
      attacking =
          ordinary.stream().filter(a -> !pressure.defense((StandardCard) a.card())).toList();
    }
    List<Action> candidates =
        !attacking.isEmpty() ? attacking : ordinary.isEmpty() ? side : ordinary;
    var withoutSupportedEnemyControl =
        candidates.stream()
            .filter(a -> continuation.opposingLeadAfter(a).filter(o -> !o.counterRisk()).isEmpty())
            .toList();
    if (!withoutSupportedEnemyControl.isEmpty()) candidates = withoutSupportedEnemyControl;
    return new PlayDecision(
        PlaySupport.cheapest(candidates, view), "탈기 근거 없는 기루 리드는 피하고 사이드로 공격합니다.");
  }

  private static Optional<PlayDecision> attackNoTrumpVoid(
      View view, PlayFacts facts, List<Action> ordinary) {
    var declarer = view.context().declarer();
    var knownVoid = ordinary.stream()
        .map(StandardPlay.class::cast)
        .filter(play -> !play.call() && facts.cards().isVoid(declarer, play.card().suit()))
        .toList();
    if (knownVoid.isEmpty()) return Optional.empty();

    var securedPoints = ordinary.stream()
        .filter(action -> action.card().points() > 0 && facts.isMasterLead(action))
        .filter(action -> !((StandardPlay) action).call())
        .toList();
    if (!securedPoints.isEmpty()) {
      return Optional.of(new PlayDecision(
          PlaySupport.highest(securedPoints), "확정 점수 승구를 확보해 선을 유지한 뒤 주공의 무문양을 압박합니다."));
    }

    var continuation = new TrickContinuation(view, facts);
    var last = view.context().history().get(view.context().history().size() - 1);
    var lastSuit = Rules.conditionsFor(Trump.NO_TRUMP, last.number(), last.cards().get(0).action())
        .leadSuit();
    var safeAttacks = knownVoid.stream()
        .filter(play -> continuation.opposingLeadAfter(play).filter(lead -> !lead.counterRisk()).isEmpty())
        .toList();
    boolean defeated = ContractFailurePressure.pointsToDefeat(view, facts) <= 0;
    Comparator<StandardPlay> priority = Comparator
        .comparing((StandardPlay play) ->
            continuation.alliedLeadAfter(play).filter(lead -> !lead.counterRisk()).isEmpty())
        .thenComparing(play -> play.card().suit() != lastSuit);
    if (defeated) {
      priority = Comparator.<StandardPlay>comparingInt(play -> -pointsAvailableInVoidAttack(play, facts))
          .thenComparing(priority);
    }
    var candidates = defeated && safeAttacks.isEmpty() ? knownVoid : safeAttacks;
    // 한 문양만 남고 주공이 무문양이면, 외부에 한 장만 남은 연결 점수는 낮은 쪽부터 압박한다.
    if (!defeated && last.winner().equals(view.self())
        && view.hand().stream().allMatch(c -> c instanceof StandardCard s && s.suit() == lastSuit)
        && facts.cards().outsideCards(lastSuit).size() <= 1) {
      var points = candidates.stream().filter(a -> a.card().points() > 0).toList();
      if (points.size() > 1)
        return points.stream().min(Comparator.comparingInt(a -> a.card().rank().value()))
            .map(a -> new PlayDecision(a, "주공의 무문양을 낮은 점수로 이어서 압박합니다.", true));
    }
    return candidates.stream()
        .min(priority.thenComparingInt(play -> PlaySupport.cost(play, view))
            .thenComparing(play -> play.card().toCode()))
        .map(action -> new PlayDecision(action, defeated
            ? "공약 실패가 확정되어 남은 점수를 더 가져올 공개 무문양을 공격합니다."
            : "주공이 공개적으로 따르지 못한 문양을 이어서 공격합니다."));
  }

  private static int pointsAvailableInVoidAttack(StandardPlay play, PlayFacts facts) {
    var suit = play.card().suit();
    return play.card().points() + (int) facts.cards().outsideCards(suit).stream()
        .filter(card -> card.points() > 0 && !facts.cards().isDesignatedFriendCard(card))
        .filter(card -> facts.locations().possibleHolders(card).stream().anyMatch(facts.teams()::isAlly))
        .count();
  }
  private static Optional<PlayDecision> pressureDeclarerAfterTrumpJoker(
      View view, PlayFacts facts, List<Action> ordinary, TrickContinuation continuation) {
    var trump = view.contract().trump();
    var history = view.context().history();
    if (trump == Trump.NO_TRUMP || history.isEmpty() || facts.cards().trumps().own().isEmpty()) {
      return Optional.empty();
    }
    var last = history.get(history.size() - 1);
    if (!last.winner().equals(view.self())
        || facts.teams().friendSeat().filter(last.leader()::equals).isEmpty()
        || !trump.matches(Rules.conditionsFor(trump, last.number(), last.cards().get(0).action()).leadSuit())
        || last.cards().stream().noneMatch(play ->
            play.seat().equals(view.self()) && play.action().card() instanceof mighty.model.Joker)) {
      return Optional.empty();
    }
    var declarer = view.context().declarer();
    return ordinary.stream().map(StandardPlay.class::cast)
        .filter(play -> !play.call() && facts.cards().isVoid(declarer, play.card().suit()))
        .filter(play -> continuation.opposingLeadAfter(play)
            .filter(lead -> !lead.counterRisk() && (!lead.ruff() || !lead.ally().equals(declarer)))
            .isEmpty())
        .min(Comparator.<StandardPlay, Boolean>comparing(play ->
                continuation.alliedLeadAfter(play).filter(lead -> !lead.counterRisk()).isEmpty())
            .thenComparingInt(play -> PlaySupport.cost(play, view)))
        .map(play -> new PlayDecision(play, "프렌드의 기루를 조커로 끊어 남긴 기루를 지키며 주공의 공개 무문양을 공격합니다."));
  }

  private static Optional<PlayDecision> openingSuitRuff(
      View view, PlayFacts facts, List<Action> ordinary, TrickContinuation continuation) {
    var history = view.context().history();
    var trump = view.contract().trump();
    if (trump == Trump.NO_TRUMP || history.size() < 2) {
      return Optional.empty();
    }
    var first = history.get(0);
    var last = history.get(history.size() - 1);
    if (!first.leader().equals(view.context().declarer())
        || !(first.cards().get(0).action() instanceof StandardPlay opening)
        || !facts.teams().isAlly(last.winner())) {
      return Optional.empty();
    }
    var suit = opening.card().suit();
    var lastSuit =
        Rules.conditionsFor(trump, last.number(), last.cards().get(0).action()).leadSuit();
    // 주공이 초구에 프렌드를 찾고도 야당에 선을 넘긴 문양이다. 다른 문양에 간한 뒤
    // 주공의 무문양이 드러나면 새 문양을 열기 전에 그 약점을 다시 압박한다.
    if (!trump.matches(suit) && lastSuit != suit && !trump.matches(lastSuit)
        && facts.teams().isAlly(first.winner()) && last.winner().equals(view.self())
        && facts.teams().friendSeat().filter(s -> first.cards().stream()
            .anyMatch(p -> p.seat().equals(s) && view.friendSelection().equals(new CardFriend(p.action().card()))))
            .isPresent()
        && facts.cards().isVoid(view.context().declarer(), lastSuit)
        && !facts.cards().isVoid(view.context().declarer(), suit)
        && last.cards().stream().anyMatch(p -> p.seat().equals(view.self())
            && p.action().card() instanceof StandardCard c && trump.matches(c.suit()))) {
      var water = ordinary.stream().filter(a -> a instanceof StandardPlay s && !s.call()
          && s.card().suit() == suit && s.card().points() == 0).toList();
      if (!water.isEmpty()) return Optional.of(new PlayDecision(PlaySupport.cheapest(water, view),
          "간으로 잡은 뒤 야당이 이겼던 프렌드 호출 문양을 다시 압박합니다.", true));
    }
    boolean tookTrumpLead =
        view.context().declarer().equals(last.leader()) && trump.matches(lastSuit);
    boolean alliedRuff =
        lastSuit == suit
            && last.cards().stream()
                .anyMatch(
                    play ->
                        play.seat().equals(last.winner())
                            && play.action().card() instanceof StandardCard card
                            && !card.equals(Rules.mighty(trump))
                            && trump.matches(card.suit()));
    if (trump.matches(suit) || (!tookTrumpLead && !alliedRuff)) {
      return Optional.empty();
    }
    var seats = view.context().playOrder().seats();
    boolean allyCanRuff =
        seats.stream()
            .filter(seat -> !seat.equals(view.self()))
            .anyMatch(seat -> facts.teams().isAlly(seat) && continuation.credibleRuff(seat, suit));
    if (!allyCanRuff) {
      return Optional.empty();
    }
    boolean enemyShort =
        seats.stream()
            .filter(seat -> !facts.teams().isAlly(seat))
            .anyMatch(
                seat ->
                    facts.locations().voidEvidence(seat, suit)
                            != CardLocationInference.VoidEvidence.NONE
                        && continuation.credibleRuff(seat, suit));
    return ordinary.stream()
        .map(action -> (StandardPlay) action)
        .filter(
            action ->
                !action.call() && action.card().suit() == suit && !facts.isSuitTop(action.card()))
        .filter(
            action ->
                !enemyShort
                    || continuation
                        .alliedLeadAfter(action)
                        .filter(lead -> lead.ruff() && !lead.counterRisk())
                        .isPresent())
        .min(
            Comparator.<StandardPlay>comparingInt(action -> -action.card().points())
                .thenComparingInt(action -> action.card().rank().value()))
        .map(
            action ->
                new PlayDecision(
                    action,
                    action.card().points() > 0
                        ? "주공의 초구 문양에 탑이 아닌 점수를 걸어 야당의 간을 유도합니다."
                        : "주공의 초구 문양을 물패로 다시 열어 야당의 간을 유도합니다."));
  }

  private static boolean preferAlliedRuffToPointLead(
      View view, TrickContinuation continuation, Optional<Action> supported, Action pointLead) {
    var pointSuit = ((StandardCard) pointLead.card()).suit();
    // 공약 실패선을 직접 위협하는 수가 없다면 주공에게 점수를 간으로 잡힐 위험도 비교합니다.
    return supported
            .flatMap(continuation::alliedLeadAfter)
            .filter(lead -> lead.ruff() && !lead.counterRisk())
            .filter(lead -> lead.voidEvidence() != CardLocationInference.VoidEvidence.NONE)
            .isPresent()
        && continuation.credibleRuff(view.context().declarer(), pointSuit);
  }

  private static Optional<Action> leadPointPressure(
      View view, PlayFacts facts, List<Action> ordinary, DeclarerPressure pressure, int pointLoad) {
    if (pointLoad < 2) {
      return Optional.empty();
    }
    return ordinary.stream()
        .filter(action -> action.card().points() > 0)
        .map(action -> (StandardPlay) action)
        .filter(action -> !action.call() && !pressure.defense(action.card()))
        // AQ처럼 점수가 둘뿐이어도 상위를 남기고 Q로 압박할 수 있습니다.
        // 단독 탑 두 문양을 이 조건으로 먼저 소모하지는 않습니다.
        .filter(
            action ->
                pointLoad >= POINT_LOAD_FOR_PRESSURE
                    || view.hand().stream()
                        .anyMatch(
                            card ->
                                card instanceof StandardCard higher
                                    && higher.suit() == action.card().suit()
                                    && higher.points() > 0
                                    && !higher.equals(Rules.mighty(view.contract().trump()))
                                    && higher.rank().value() > action.card().rank().value()))
        // 동료의 승리를 확정해야만 걸 수 있는 점수가 아닙니다. 수비 가치는 별도로 남깁니다.
        .min(
            Comparator.<StandardPlay>comparingInt(
                    action ->
                        facts.cards().isVoid(view.context().declarer(), action.card().suit())
                            ? 0
                            : 1)
                .thenComparingInt(action -> action.card().rank().value()))
        .map(Action.class::cast);
  }
}
