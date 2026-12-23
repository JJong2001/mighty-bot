package mighty.ai.play;

import mighty.ai.PersonalStrategyDefaults;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import mighty.ai.play.declarer.DeclarerStrategy;
import mighty.ai.play.friend.FriendStrategy;
import mighty.ai.play.friend.TrumpJokerFriendHandoff;
import mighty.ai.play.opposition.OppositionStrategy;
import mighty.ai.play.opposition.OppositionFutureForecast;
import mighty.ai.play.opposition.OppositionOptions;
import mighty.ai.play.opposition.OppositionSuitSharing;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.action.JokerLead;
import mighty.game.action.StandardPlay;
import mighty.game.friend.CardFriend;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Trump;
import mighty.model.Rank;

/**
 * 문서의 안전·지원 규칙을 선과 따라내기에 적용하는 공통 플레이 정책입니다.
 */
public final class RulePlayPolicy implements PlayPolicy {

  private static final OppositionOptions OPPOSITION_OPTIONS = OppositionOptions.system();
  private static final boolean OPPOSITION_FORECAST_TRACE =
      Boolean.getBoolean("mighty.diagnostic.oppositionForecast");
  private final boolean reuse;

  public RulePlayPolicy() {
    this(true);
  }

  RulePlayPolicy(boolean reuse) {
    this.reuse = reuse;
  }

  private final DeclarerStrategy declarerStrategy = new DeclarerStrategy();
  private final RoleStrategy friendStrategy = new FriendStrategy();
  private final OppositionStrategy oppositionStrategy = new OppositionStrategy();

  @Override
  public Action choose(View view) {
    return recommend(view).action();
  }

  /**
   * 선택 이유도 함께 반환해 당시 판단과 이후 교정을 구분할 수 있게 합니다.
   */
  public PlayDecision recommend(View view) {
    return recommend(view, null);
  }

  /**
   * 관측한 실제 턴만 기록하며 내부 비교 대국은 별도 기록하지 않습니다.
   */
  public PlayDecision recommend(View view, java.util.function.Consumer<TurnTrace> observer) {
    checkCancellation();
    Objects.requireNonNull(view);
    PlayFacts facts = new PlayFacts(view, reuse);
    List<Action> legal = policyCandidates(view, facts);
    if (observer == null) return finalRecommendation(view, facts, legal, false);
    return TurnTrace.collect(
        view,
        facts,
        facts.legalActions(),
        legal,
        () -> finalRecommendation(view, facts, legal, true),
        observer);
  }

  private PlayDecision finalRecommendation(View view, PlayFacts facts, List<Action> legal,
                                           boolean traced) {
    var settingPoint = OppositionStrategy.guaranteedSetPoint(view, facts);
    if (settingPoint.isPresent()) return validate(facts, settingPoint.get());
    var mainFirst = NoTrumpMainFirstMightyCall.choose(view, facts);
    if (mainFirst.isPresent()) return validate(facts, mainFirst.get());
    var controlled = ControlledMainLoss.choose(view, facts, legal);
    if (controlled.isPresent()) return validate(facts, controlled.get());
    var cover = JokerCoveredLoss.choose(view, facts, legal);
    if (cover.isPresent()) return validate(facts, cover.get());
    var returned = ReturnedSuitRecovery.choose(view, facts, legal);
    if (returned.isPresent()) return validate(facts, returned.get());
    var selected = TrumpJokerFriendHandoff.apply(view, facts,
        () -> compareNormalRecommendation(view, facts, legal, traced));
    return validate(facts, mighty.ai.play.friend.MightyFriendLateWinnerManagement.protect(view, facts, TurnTrace.changed(view, "F08 uncertain trump point support", selected,
        PointExposurePlan.protectUnsettledTrump(view, facts, selected))));
  }

  private PlayDecision compareNormalRecommendation(View view, PlayFacts facts, List<Action> legal,
                                                  boolean traced) {
    var baseline = compareScoreOpportunity(view, facts, legal);
    baseline = TurnTrace.changed(view, "D09 declarer opening signal", baseline,
        NoTrumpOpeningHonorSignal.prefer(view, legal, baseline));
    if (Boolean.parseBoolean(System.getProperty(NoTrumpJokerFriendTiming.EXPERIMENT, "true"))) {
      baseline = TurnTrace.changed(view, "declarer:joker-friend-timing", baseline,
          NoTrumpJokerFriendTiming.prefer(view, facts, legal, baseline));
    }
    if (Boolean.parseBoolean(System.getProperty(NoTrumpJokerFriendTiming.RETURN_EXPERIMENT, "true"))) {
      baseline = TurnTrace.changed(view, "friend:joker-ordinary-return", baseline,
          NoTrumpJokerFriendTiming.preferOrdinaryReturn(view, facts, legal, baseline));
    }
    if (traced && view.role() == Role.FRIEND && Boolean.getBoolean("mighty.diagnostic.friendIntent")) {
      var frame = FriendIntentAssessment.inspect(view, facts, facts.legalActions());
      var agreement = FriendIntentAssessment.compare(frame, legal, baseline.action());
      TurnTrace.compared(view, "friend-intent:shadow", baseline.action(), baseline.action(),
          agreement + " " + frame);
    }
    if (view.role() != Role.OPPOSITION || !OPPOSITION_OPTIONS.forecast() && !(traced && OPPOSITION_FORECAST_TRACE)) {
      return validate(facts, sideLoss(view, facts, legal, manageJoker(view, facts, legal, shareOppositionSuits(view, facts, baseline))));
    }
    var trial = OppositionFutureForecast.improve(view, facts, legal, baseline);
    if (traced && OPPOSITION_FORECAST_TRACE) {
      var lines = OppositionFutureForecast.inspect(view, facts, facts.legalActions());
      TurnTrace.compared(view, "야당 미래 승구 진단 (선택 전후)", baseline.action(), trial.action(),
          (OPPOSITION_OPTIONS.forecast() ? "실험 활성: " : "진단 전용: ") + lines);
    }
    if (!OPPOSITION_OPTIONS.forecast()) return validate(facts, sideLoss(view, facts, legal, manageJoker(view, facts, legal, shareOppositionSuits(view, facts, baseline))));
    var confirmed = TurnTrace.changed(view, "야당 공통 승구 전망 최종 비교", baseline, trial);
    if (OPPOSITION_OPTIONS.attackRefresh()) {
      confirmed = TurnTrace.changed(view, "야당 득점 뒤 공격 재평가", confirmed,
          OppositionFutureForecast.refreshAfterAttack(view, facts, legal, confirmed));
    }
    return validate(facts, manageJoker(view, facts, legal, shareOppositionSuits(view, facts, confirmed)));
  }

  private static PlayDecision manageJoker(View view, PlayFacts facts, List<Action> legal, PlayDecision original) {
    if (!view.hand().contains(Joker.INSTANCE)) return original;
    var decision = switch (view.role()) {
      case DECLARER -> D07Declarer.adjust(view, facts, legal, original);
      case FRIEND -> mighty.ai.play.friend.D07Friend.adjust(view, facts, legal, original);
      case OPPOSITION -> mighty.ai.play.opposition.D07Opposition.adjust(view, facts, legal, original);
      default -> original;
    };
    return TurnTrace.changed(view, "D07 joker resource decision", original, decision);
  }

  private static boolean enabledJokerExperiment(View view) {
    return switch (view.role()) {
      case DECLARER -> Boolean.getBoolean(D07Declarer.OPTION);
      case FRIEND -> Boolean.getBoolean("mighty.experimental.friendJokerManagement");
      case OPPOSITION -> Boolean.getBoolean("mighty.experimental.oppositionJokerManagement");
      default -> false;
    };
  }

  private static PlayDecision shareOppositionSuits(View view, PlayFacts facts, PlayDecision baseline) {
    return TurnTrace.changed(view, "O04 opposition suit sharing", baseline,
        OppositionSuitSharing.prefer(view, facts, baseline));
  }

  private PlayDecision compareScoreOpportunity(View view, PlayFacts facts, List<Action> legal) {
    if (PersonalStrategyDefaults.enabled(NoTrumpFriendWinnerYield.REFINED)) {
      return NoTrumpFriendWinnerYield.refine(view, facts, legal,
          () -> compareScoreOpportunityCore(view, facts, legal));
    }
    var yield = NoTrumpFriendWinnerYield.choose(view, facts, legal);
    if (yield.isPresent()) return yield.orElseThrow();
    return compareScoreOpportunityCore(view, facts, legal);
  }

  private PlayDecision compareScoreOpportunityCore(View view, PlayFacts facts, List<Action> legal) {
    var unblock = FriendStrategy.unblock(view, facts, legal);
    if (unblock.isPresent()) return unblock.get();
    var draw = MightyDrawPlay.choose(view, facts, legal);
    if (draw.isPresent()) {
      return draw.get();
    }
    var mightyDraw = MightyDrawJokerPlay.choose(view, facts, legal);
    if (mightyDraw.isPresent()) return mightyDraw.get();
    var midToss = NoTrumpMidTossPlay.choose(view, facts, legal);
    if (midToss.isPresent()) return midToss.get();
    var toss = NoTrumpTossPlay.choose(view, facts, legal);
    if (toss.isPresent()) return toss.get();
    var shedding = OneTrickShedding.choose(view, facts, legal);
    if (shedding.isPresent()) return shedding.get();
    var promotion = designatedKingOpeningResponse(view, facts, legal);
    if (promotion.isPresent()) return promotion.get();
    var handoff = explicitNoTrumpMightyHandoff(view, facts, legal);
    if (handoff.isPresent()) return handoff.get();
    var closeout = MightyFriendTrumpCloseout.choose(view, facts, legal);
    if (closeout.isPresent()) return closeout.get();
    var openingFriendReturn = FirstFriendNoTrumpHandoff.choose(view, facts, legal);
    if (openingFriendReturn.isPresent()) return openingFriendReturn.get();
    var pressure = honorPressure(view, facts, legal);
    if (pressure.isPresent()) {
      return pressure.get();
    }
    var run = finishNoTrumpRun(view, facts, legal);
    if (run.isPresent()) return run.get();
    var rotation = NoTrumpMightyRotation.choose(view, facts, legal);
    if (rotation.isPresent()) return rotation.orElseThrow();
    var directedRotation = NoTrumpMightyJokerRotation.choose(view, facts, legal);
    if (directedRotation.isPresent()) return directedRotation.orElseThrow();
    var recoveryWithMainToDevelop = NoTrumpFriendReturnRecovery.choose(view, facts, legal);
    if (recoveryWithMainToDevelop.isPresent()) return recoveryWithMainToDevelop.get();
    if (view.role() == Role.DECLARER && !view.trick().isEmpty()
        && view.hand().contains(Joker.INSTANCE)) {
      var recovery = HonorGambleTrial.declarerRecovery(view, facts, legal, this);
      if (recovery.isPresent()) {
        return recovery.get();
      }
    }
    var proposed = compareDecisions(view, facts, legal);
    var selected = TurnTrace.changed(view, "일반 탑으로 선 확보", proposed,
        preserveSpecialControls(view, facts, legal, proposed));
    // 탐색/역기/연결 신호가 점수 확보를 다시 덮어쓰지 않도록 실제 반환 직전에 비교합니다.
    var scoring = TurnTrace.changed(view, "후속 통제와 현재 득점 비교", selected,
        ScoreOpportunity.compare(view, facts, legal, selected));
    if (view.role() == Role.OPPOSITION && !view.trick().isEmpty()
        && view.hand().contains(Joker.INSTANCE)) {
      return TurnTrace.changed(view, "야당 조커와 일반 카드의 후속 구 비교", scoring,
          HonorGambleTrial.compareOppositionJoker(view, facts, legal, scoring, this));
    }
    return TurnTrace.changed(view, "조커 사용 구 비교", scoring,
        new TrickContinuation(view, facts).compareJokerTiming(scoring, legal));
  }

  private PlayDecision compareDecisions(View view, PlayFacts facts, List<Action> legal) {
    var opening = preparedOpening(view, legal);
    if (opening.isPresent()) {
      return opening.get();
    }
    var sweep = LastTrumpJokerSweep.choose(view, facts, legal);
    if (sweep.isPresent()) {
      return sweep.get();
    }
    var openingResponse = openingMightyResponse(view, facts, legal);
    if (openingResponse.isPresent()) {
      if (!openingResponse.get().action().card().equals(Rules.mighty(view.contract().trump()))) {
        return finishDecision(openingResponse.get(), view, facts, legal);
      }
      return TurnTrace.changed(
          view,
          "초구 일반 지원 비교",
          openingResponse.get(),
          HonorGamble.compareOpeningResponse(view, facts, legal, openingResponse.get(), this));
    }
    var usual = usualDecision(view, facts, legal);
    if (FriendSupportIntent.protectMightyHandoff(view, facts, usual.action())) {
      return usual;
    }
    var pressure = NoTrumpMainPressure.considerAgainstRiskySweep(view, facts, legal, usual);
    if (pressure.isPresent()) {
      return TurnTrace.changed(view, "노기루 주력 압박과 조커콜 위험 비교", usual,
          HonorGambleTrial.compareMainPressure(view, facts, usual, pressure.orElseThrow(), this));
    }
    var top = spreadTopLead(view, facts, legal);
    if (top.isPresent() && !top.get().action().equals(usual.action())) {
      return TurnTrace.changed(
          view,
          "연결 탑 선출 비교",
          usual,
          HonorGambleTrial.compareSpreadLead(view, facts, usual, top.get(), this));
    }
    var ruffLeads = LastTrumpSupport.candidates(view, facts, legal, usual.action());
    if (!ruffLeads.isEmpty()) {
      return TurnTrace.changed(
          view,
          "프렌드 간 전개 비교",
          usual,
          HonorGambleTrial.compareRuffLeads(view, facts, usual, ruffLeads, this));
    }
    return TurnTrace.changed(
        view, "일반 승리 시도 비교", usual, HonorGamble.choose(view, facts, legal, usual, this));
  }

  // 비교 대국은 각 자리의 관측만 사용하고 평가 중 다시 가상 대국을 열지 않습니다.

  /**
   * 공약 비교용 대국에서 추가 가상 대국 없이 관측 기반 규칙으로 카드를 고릅니다.
   */
  static final String TRIAL_JOKER_RECOVERY = "mighty.experimental.trialJokerRecovery";

  public Action chooseForContractTrial(View view) {
    checkCancellation();
    var facts = new PlayFacts(view, reuse);
    var legal = policyCandidates(view, facts);
    if (view.role() != Role.FRIEND) return contractTrial(view, facts, legal);
    var selected = TrumpJokerFriendHandoff.apply(view, facts,
        () -> new PlayDecision(contractTrial(view, facts, legal), "Contract trial."));
    return validate(facts, mighty.ai.play.friend.MightyFriendLateWinnerManagement.protect(view, facts, PointExposurePlan.protectUnsettledTrump(view, facts, selected))).action();
  }

  private Action contractTrial(View view, PlayFacts facts, List<Action> legal) {
    return contractTrial(view, facts, legal, true);
  }

  Action chooseForEarlyLossTrial(View view) {
    checkCancellation();
    var facts = new PlayFacts(view, reuse);
    var selected = new PlayDecision(contractTrial(view, facts, policyCandidates(view, facts), false),
        "Early-loss continuation.");
    return validate(facts, mighty.ai.play.friend.MightyFriendLateWinnerManagement.protect(view, facts, PointExposurePlan.protectUnsettledTrump(view, facts, selected))).action();
  }

  private Action contractTrial(View view, PlayFacts facts, List<Action> legal, boolean earlyLoss) {
    var settingPoint = OppositionStrategy.guaranteedSetPoint(view, facts);
    if (settingPoint.isPresent()) return validate(facts, settingPoint.get()).action();
    var mainFirst = NoTrumpMainFirstMightyCall.choose(view, facts);
    if (mainFirst.isPresent()) return validate(facts, mainFirst.get()).action();
    var controlled = ControlledMainLoss.choose(view, facts, legal);
    if (controlled.isPresent()) return validate(facts, controlled.get()).action();
    var cover = JokerCoveredLoss.choose(view, facts, legal);
    if (cover.isPresent()) return validate(facts, cover.get()).action();
    var returned = ReturnedSuitRecovery.choose(view, facts, legal);
    if (returned.isPresent()) return validate(facts, returned.get()).action();
    if (OppositionSuitSharing.applies(view)) {
      var baseline = shareOppositionSuits(view, facts, fastDecision(view, facts, legal, false));
      return manageJoker(view, facts, legal, baseline).action();
    }
    if (enabledJokerExperiment(view) && view.hand().contains(Joker.INSTANCE)) {
      var baseline = fastDecision(view, facts, legal, false);
      if (Boolean.getBoolean(TRIAL_JOKER_RECOVERY) && baseline.action().card() == Joker.INSTANCE
          && view.role() == Role.DECLARER && view.contract().trump() == Trump.NO_TRUMP
          && !view.trick().isEmpty() && !view.context().history().isEmpty()) {
        baseline = trialJokerRecovery(view, facts, legal, baseline);
      }
      baseline = NoTrumpOpeningHonorSignal.prefer(view, legal, baseline);
      var managed = manageJoker(view, facts, legal, baseline);
      return validate(facts, earlyLoss ? sideLoss(view, facts, legal, managed) : sideLossLegacy(view, facts, legal, managed)).action();
    }
    var baseline = NoTrumpOpeningHonorSignal.prefer(view, legal, fastDecision(view, facts, legal, false));
    if (Boolean.getBoolean(TRIAL_JOKER_RECOVERY) && baseline.action().card() == Joker.INSTANCE
        && view.role() == Role.DECLARER && view.contract().trump() == Trump.NO_TRUMP
        && !view.trick().isEmpty() && !view.context().history().isEmpty())
      baseline = trialJokerRecovery(view, facts, legal, baseline);
    return (earlyLoss ? sideLoss(view, facts, legal, baseline) : sideLossLegacy(view, facts, legal, baseline)).action();
  }

  private static PlayDecision sideLoss(View view, PlayFacts facts, List<Action> legal,
                                       PlayDecision baseline) {
    var existing = sideLossLegacy(view, facts, legal, baseline);
    return TurnTrace.changed(view, "D18 early unavoidable loss", existing,
        EarlyLossTiming.prefer(view, facts, legal, existing));
  }

  private static PlayDecision sideLossLegacy(View view, PlayFacts facts, List<Action> legal,
                                             PlayDecision baseline) {
    var promoted = NoTrumpMightyJokerRotation.preserveAfterPromotion(view, facts, legal, baseline);
    if (promoted.isPresent())
      return TurnTrace.changed(view, "D08-R2 already promoted", baseline, promoted.orElseThrow());
    if (!PersonalStrategyDefaults.enabled(NoTrumpSideLoss.OPTION) || view.role() != Role.DECLARER
        || NoTrumpMightyJokerRotation.choose(view, facts, legal)
            .filter(plan -> plan.action().equals(baseline.action())).isPresent()) return baseline;
    return TurnTrace.changed(view, "D16 budgeted loss", baseline,
        NoTrumpSideLoss.prefer(view, facts, legal, baseline));
  }

  private static PlayDecision trialJokerRecovery(View view, PlayFacts facts, List<Action> legal,
                                                PlayDecision baseline) {
    var leader = view.trick().get(0).seat();
    if (!facts.teams().isAlly(leader) || leader.equals(view.self())
        || !view.hand().contains(Rules.mighty(Trump.NO_TRUMP))) return baseline;
    var alternative = preserveSpecialControls(view, facts, legal, baseline);
    if (alternative.action().equals(baseline.action())) return baseline;
    var returnSuit = facts.conditions().leadSuit();
    // An already safe ordinary cover leaves the immediate outcome unchanged.
    // Preserve the Joker only with a separate suit where its choice of suit
    // can advance a real run, and a distinct recovery card still available.
    for (var suit : mighty.model.Suit.values()) {
      if (suit == returnSuit) continue;
      var held = view.hand().stream().filter(c -> c instanceof StandardCard card
          && card.suit() == suit && !card.equals(Rules.mighty(Trump.NO_TRUMP)))
          .map(StandardCard.class::cast).toList();
      if (held.size() < 3) continue;
      int high = held.stream().mapToInt(c -> c.rank().value()).max().orElseThrow();
      long blockers = facts.cards().outsideCards(suit).stream()
          .filter(c -> c.rank().value() > high).count();
      if (blockers > 0 && blockers <= 2) return alternative;
    }
    return baseline;
  }

  PlayDecision usualDecision(View view) {
    return usualDecision(view, true);
  }

  private PlayDecision usualDecision(View view, boolean planOpposition) {
    checkCancellation();
    var facts = new PlayFacts(view, reuse);
    var legal = policyCandidates(view, facts);
    var decision = fastDecision(view, facts, legal, planOpposition);
    return planOpposition ? decision : NoTrumpOpeningHonorSignal.prefer(view, legal, decision);
  }

  private PlayDecision fastDecision(View view, PlayFacts facts, List<Action> legal, boolean planOpposition) {
    var settingPoint = OppositionStrategy.guaranteedSetPoint(view, facts);
    if (settingPoint.isPresent()) return validate(facts, settingPoint.get());
    if (PersonalStrategyDefaults.enabled(NoTrumpFriendWinnerYield.REFINED)) {
      return NoTrumpFriendWinnerYield.refine(view, facts, legal,
          () -> fastDecisionCore(view, facts, legal, planOpposition));
    }
    return NoTrumpFriendWinnerYield.choose(view, facts, legal).orElseGet(() -> fastDecisionCore(view, facts, legal, planOpposition));
  }

  private PlayDecision fastDecisionCore(View view, PlayFacts facts, List<Action> legal, boolean planOpposition) {
    return FriendStrategy.unblock(view, facts, legal)
        .or(() -> MightyDrawPlay.choose(view, facts, legal))
        .or(() -> MightyDrawJokerPlay.choose(view, facts, legal))
        .or(() -> NoTrumpMidTossPlay.choose(view, facts, legal))
        .or(() -> NoTrumpTossPlay.choose(view, facts, legal))
        .or(() -> OneTrickShedding.choose(view, facts, legal))
        .or(() -> designatedKingOpeningResponse(view, facts, legal))
        .or(() -> explicitNoTrumpMightyHandoff(view, facts, legal))
        .or(() -> MightyFriendTrumpCloseout.choose(view, facts, legal))
        .or(() -> FirstFriendNoTrumpHandoff.choose(view, facts, legal))
        .or(() -> honorPressure(view, facts, legal))
        .or(() -> finishNoTrumpRun(view, facts, legal))
        .or(() -> preparedOpening(view, legal))
        .or(() -> NoTrumpMightyRotation.choose(view, facts, legal))
        .or(() -> NoTrumpMightyJokerRotation.choose(view, facts, legal))
        .or(() -> NoTrumpFriendReturnRecovery.choose(view, facts, legal))
        .or(() -> openingMightyResponse(view, facts, legal))
        .or(() -> LastTrumpJokerSweep.choose(view, facts, legal))
        .orElseGet(() -> usualDecision(view, facts, legal, planOpposition));
  }

  private static Optional<PlayDecision> designatedKingOpeningResponse(
      View view, PlayFacts facts, List<Action> legal) {
    var trump = view.contract().trump();
    if (view.role() != Role.FRIEND || !view.trickNumber().isFirst() || view.trick().isEmpty()
        || !(view.friendSelection() instanceof CardFriend selected)
        || !(selected.card() instanceof StandardCard king) || king.rank() != Rank.KING
        || trump.matches(king.suit()) || !view.hand().contains(king)) return Optional.empty();

    var first = view.trick().get(0);
    if (!first.seat().equals(view.context().declarer())
        || !(first.action() instanceof StandardPlay lead) || lead.call()
        || lead.card().suit() != king.suit() || lead.card().points() != 0
        || lead.card().equals(Rules.mighty(trump))) {
      return Optional.empty();
    }
    if (facts.isAllyTrickSecured()) {
      return legal.stream()
          .filter(a -> a instanceof StandardPlay ordinary && !ordinary.card().equals(king)
              && !ordinary.card().equals(Rules.mighty(trump))
              && !facts.winningActions().contains(a))
          .min(java.util.Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()))
          .map(a -> new PlayDecision(a, "이미 여당이 확보한 초구에서는 지정 K를 남깁니다.", true));
    }
    return facts.winningActions().stream()
        .filter(legal::contains)
        .filter(a -> a.card().equals(king))
        .findFirst()
        .map(a -> new PlayDecision(a, "주공의 낮은 초구에 지정 K로 응답해 같은 문양의 상위 승격을 돕습니다.", true));
  }

  // A low lead of the Mighty suit after declarer cashes an outside ace is a handoff,
  // not an invitation to gamble on a low ordinary follow in a rollout.
  private static Optional<PlayDecision> explicitNoTrumpMightyHandoff(
      View view, PlayFacts facts, List<Action> legal) {
    if (view.role() != Role.FRIEND || view.contract().trump() != Trump.NO_TRUMP
        || view.context().history().size() != 1 || view.trick().isEmpty()) {
      return Optional.empty();
    }
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    var declarer = view.context().declarer();
    var first = view.context().history().get(0);
    var lead = view.trick().get(0);
    if (!view.friendSelection().equals(new CardFriend(mighty))
        || !first.leader().equals(declarer) || !first.winner().equals(declarer)
        || !(first.cards().get(0).action() instanceof StandardPlay opening)
        || opening.card().rank() != Rank.ACE || opening.card().suit() == mighty.suit()
        || !lead.seat().equals(declarer)
        || !(lead.action() instanceof StandardPlay low) || low.call()
        || low.card().suit() != mighty.suit() || low.card().points() != 0) {
      return Optional.empty();
    }

    var cover = legal.stream().filter(a -> a.card().equals(mighty)).findFirst();
    if (cover.isEmpty()) return Optional.empty();
    var ordinary = legal.stream().filter(a -> a instanceof StandardPlay ordinaryPlay
        && !ordinaryPlay.call() && !a.card().equals(mighty)).toList();
    var winning = facts.winningActions();
    if (facts.isAllyTrickSecured()) {
      var follow = ordinary.stream().filter(a -> !winning.contains(a)).findFirst();
      if (follow.isPresent()) return follow.map(a ->
          new PlayDecision(a, "이미 확보된 여당 구에는 마이티를 아낍니다.", true));
    }
    var takeover = ordinary.stream().filter(winning::contains)
        .filter(a -> facts.isSecured(new PublicPlay(view.self(), a)))
        .min(java.util.Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()));
    if (takeover.isPresent()) return takeover.map(a ->
        new PlayDecision(a, "일반 카드로 선을 확실히 받을 수 있어 마이티를 아낍니다.", true));
    return cover.map(a -> new PlayDecision(a, "노기루 주공의 낮은 마이티 문양에 선을 받습니다.", true));
  }

  private static Optional<PlayDecision> honorPressure(View v, PlayFacts facts, List<Action> legal) {
    var trump = v.contract().trump();
    var mighty = Rules.mighty(trump);
    if (!v.friendSelection().equals(new CardFriend(mighty))) {
      return Optional.empty();
    }
    if (v.role() == Role.FRIEND && !v.trick().isEmpty()) {
      var lead = v.trick().get(0);
      if (!lead.seat().equals(v.context().declarer())
          || !(lead.action().card() instanceof StandardCard high)
          || high.points() == 0 || high.rank() == Rank.ACE
          || trump != Trump.NO_TRUMP && !trump.matches(high.suit())) {
        return Optional.empty();
      }
      var ace = new StandardCard(high.suit(), Rank.ACE);
      if (ace.equals(mighty) || !fromKing(v, high, v.context().history().size())
          || v.context().history().stream().flatMap(t -> t.cards().stream())
          .anyMatch(p -> p.action().card().equals(ace))) {
        return Optional.empty();
      }
      var winner = facts.currentWinner().orElseThrow();
      var cover = legal.stream().filter(a -> a.card().equals(mighty)).findFirst();
      if (cover.isEmpty()) {
        return Optional.empty();
      }
      if (winner.action().card().equals(ace)) {
        return Optional.of(new PlayDecision(cover.get(), "외부 A를 마이티로 잡고 주공의 후속 상위를 살립니다.", true));
      }
      if (!winner.seat().equals(lead.seat())) {
        return Optional.empty();
      }
      return legal.stream().filter(a -> a.card() instanceof StandardCard low && !low.equals(mighty)
              && (low.suit() == high.suit() ? low.rank().value() < high.rank().value()
              : low.points() == 0 && !low.equals(Rules.gun(trump))))
          .min(java.util.Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()))
          .map(a -> new PlayDecision(a, "주공이 이기는 동안 낮게 따르고 외부 상위에 대비합니다.", true));
    }
    if (v.role() != Role.DECLARER || !v.trick().isEmpty() || v.context().history().isEmpty()) {
      return Optional.empty();
    }
    var history = v.context().history();
    var last = history.get(history.size() - 1);
    if (!last.leader().equals(v.self()) || !last.winner().equals(v.self())
        || !(last.cards().get(0).action().card() instanceof StandardCard high)
        || high.points() == 0 || high.rank() == Rank.ACE
        || trump != Trump.NO_TRUMP && !trump.matches(high.suit())) {
      return Optional.empty();
    }
    var ace = new StandardCard(high.suit(), Rank.ACE);
    if (ace.equals(mighty) || v.hand().contains(ace)
        || history.stream().flatMap(t -> t.cards().stream())
        .anyMatch(p -> p.action().card().equals(ace))) {
      return Optional.empty();
    }
    if (!fromKing(v, high, history.size() - 1)) {
      return Optional.empty();
    }
    return legal.stream().filter(a -> a.card() instanceof StandardCard next
            && next.suit() == high.suit() && next.points() > 0
            && next.rank().value() == high.rank().value() - 1)
        .map(a -> new PlayDecision(a, "외부 A가 남아 연속 상위로 압박합니다.", true)).findFirst();
  }

  private static boolean fromKing(View v, StandardCard high, int preceding) {
    for (int rank = high.rank().value() + 1; rank <= Rank.KING.value(); rank++) {
      if (preceding == 0) {
        return false;
      }
      var prior = v.context().history().get(--preceding);
      if (!prior.leader().equals(v.context().declarer()) || !prior.winner().equals(prior.leader())
          || !(prior.cards().get(0).action().card() instanceof StandardCard card)
          || card.suit() != high.suit() || card.rank().value() != rank) {
        return false;
      }
    }
    return true;
  }

  PlayDecision spreadTopContinuation(View view) {
    checkCancellation();
    var facts = new PlayFacts(view, reuse);
    var legal = policyCandidates(view, facts);
    return MightyDrawPlay.choose(view, facts, legal)
        .or(() -> MightyDrawJokerPlay.choose(view, facts, legal))
        .or(() -> NoTrumpMidTossPlay.choose(view, facts, legal))
        .or(() -> NoTrumpTossPlay.choose(view, facts, legal))
        .or(() -> OneTrickShedding.choose(view, facts, legal))
        .or(() -> designatedKingOpeningResponse(view, facts, legal))
        .or(() -> explicitNoTrumpMightyHandoff(view, facts, legal))
        .or(() -> finishNoTrumpRun(view, facts, legal))
        .or(() -> preparedOpening(view, legal))
        .or(() -> NoTrumpMightyRotation.choose(view, facts, legal))
        .or(() -> NoTrumpMightyJokerRotation.choose(view, facts, legal))
        .or(() -> NoTrumpFriendReturnRecovery.choose(view, facts, legal))
        .or(() -> openingMightyResponse(view, facts, legal))
        .or(() -> LastTrumpJokerSweep.choose(view, facts, legal))
        .or(() -> spreadTopLead(view, facts, legal))
        .orElseGet(() -> usualDecision(view, facts, legal));
  }

  private static Optional<PlayDecision> soloJokerRecovery(
      View view, PlayFacts facts, List<Action> legal) {
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (view.role() != Role.DECLARER || view.contract().trump() != Trump.NO_TRUMP
        || view.friendSelection() != SpecialFriend.NONE || !view.hand().contains(mighty)
        || view.hand().contains(Rules.gun(Trump.NO_TRUMP))
        || !view.hand().stream().allMatch(facts::isSuitTop)) {
      return Optional.empty();
    }
    boolean external = facts.cards().outsideCards().contains(Joker.INSTANCE);
    if (!view.trick().isEmpty() || view.hand().size() == 2 && external) {
      return legal.stream().filter(a -> a.card().equals(mighty)).findFirst()
          .map(a -> new PlayDecision(a, "마이티로 회수하거나 마지막 조커 사용 기회를 막습니다.", true));
    }
    if (!external || view.trickNumber().isFirst()) return Optional.empty();
    return legal.stream().filter(a -> !a.card().equals(mighty))
        .min(java.util.Comparator.comparingLong((Action a) -> view.hand().stream()
            .filter(c -> c instanceof StandardCard s && s.suit() == ((StandardCard) a.card()).suit())
            .count()).thenComparingInt(a -> -((StandardCard) a.card()).rank().value()))
        .map(a -> new PlayDecision(a, "짧은 문양의 탑부터 쓰고 마이티를 남깁니다.", true));
  }

  // 흘릴 패가 한 장뿐이면 회수보다 먼저 주력의 확정 승구를 모두 챙긴다.
  private static Optional<PlayDecision> finishNoTrumpRun(
      View view, PlayFacts facts, List<Action> legal) {
    var solo = soloJokerRecovery(view, facts, legal);
    if (solo.isPresent()) return solo;
    if (view.role() != Role.DECLARER || !view.trick().isEmpty()
        || view.contract().trump() != Trump.NO_TRUMP || view.hand().size() < 2
        || view.trickNumber().value() <= 2 || view.hand().contains(Joker.INSTANCE)
        || facts.cards().outsideCards().contains(Joker.INSTANCE)) {
      return Optional.empty();
    }
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (facts.cards().outsideCards().contains(mighty)) {
      return Optional.empty();
    }
    var suit = mighty.suit();
    long count = view.hand().stream().filter(c -> c instanceof StandardCard s && s.suit() == suit)
        .count();
    if (count != view.hand().size() - 1) {
      return Optional.empty();
    }
    var outside = facts.cards().outsideCards(suit);
    if (!outside.isEmpty()) {
      if (outside.size() != 1 || count < 2 || !view.hand().contains(mighty)) {
        return Optional.empty();
      }
      // 일반 스페이드로도 마지막 외부 카드를 뺄 수 있으면 마이티를 남긴다.
      if (legal.stream().anyMatch(a -> a.card() instanceof StandardCard s && s.suit() == suit
          && !s.equals(mighty) && s.rank().value() > outside.get(0).rank().value())) {
        return Optional.empty();
      }
    } else if (view.hand().contains(mighty)) {
      return Optional.empty();
    }
    return legal.stream().filter(a -> a.card() instanceof StandardCard s && s.suit() == suit)
        .max(java.util.Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()))
        .map(a -> new PlayDecision(a, "외부 스페이드를 소진하고 주력 승구를 먼저 확보합니다.", true));
  }

  private static Optional<PlayDecision> preparedOpening(View view, List<Action> legal) {
    if (view.role() != Role.DECLARER || !view.trick().isEmpty()
        || !(view.privateInfo() instanceof mighty.game.observation.DeclarerInfo info)) {
      return Optional.empty();
    }
    var trump = view.contract().trump();
    boolean mightyControlled = trump == Trump.NO_TRUMP && view.hand().contains(Rules.mighty(trump))
        || view.friendSelection().equals(new CardFriend(Rules.mighty(trump)));
    boolean plannedCall = mightyControlled && !view.hand().contains(Joker.INSTANCE)
        && info.secondLead().filter(Rules.gun(trump)::equals).isPresent();
    if (view.trickNumber().value() == 2 && info.secondLead().isPresent()
        && (plannedCall
        || view.context().friendStatus() instanceof mighty.game.friend.UnrevealedFriend)) {
      var first = view.context().history().get(0);
      if (first.leader().equals(view.self()) && first.winner().equals(view.self())
          && info.openingLead().filter(opening -> NoTrumpOpeningHonorSignal.matches(
              view, opening, first.cards().get(0).action().card())).isPresent()) {
        return info.secondLead().map(card -> new StandardPlay(card, plannedCall))
            .filter(legal::contains)
            .map(action -> new PlayDecision(action, plannedCall
                ? "준비한 조커콜로 조커를 소거합니다."
                : "사이드 A로 확보한 선에서 준비한 문양으로 지정 프렌드를 찾습니다.", true));
      }
    }
    if (view.trickNumber().value() == 2 && info.openingLead().isEmpty()
        && view.context().friendStatus() instanceof mighty.game.friend.UnrevealedFriend) {
      var first = view.context().history().get(0);
      if (first.leader().equals(view.self()) && first.winner().equals(view.self())
          && first.cards().get(0).action().card() instanceof StandardCard opened) {
        var preOpening = new java.util.ArrayList<>(view.hand());
        preOpening.add(opened);
        if (mighty.ai.planning.SideSupport.mightySingletonCash(
            preOpening, info.discardedCards(), trump, view.friendSelection()).filter(opened::equals).isPresent()) {
          return mighty.ai.planning.SideSupport.lowTrumpDraw(view.hand(), trump)
              .map(card -> new StandardPlay(card, false)).filter(legal::contains)
              .map(action -> new PlayDecision(action, "Draw trump after the allied-Mighty singleton cash.", true));
        }
      }
    }
    if (!view.trickNumber().isFirst()) {
      return Optional.empty();
    }
    // Unprepared playback still recognizes the same tactical route as preparation.
    var lead = info.openingLead().or(() -> mighty.ai.planning.SideSupport.mightySingletonCash(
        view.hand(), info.discardedCards(), trump, view.friendSelection()));
    return lead.map(card -> new StandardPlay(card, false))
        .filter(legal::contains)
        .map(action -> new PlayDecision(action, info.secondLead().isPresent()
            ? "사이드 A로 초구를 확보해 프렌드의 별도 승구를 준비합니다."
            : view.friendSelection() == mighty.game.friend.SpecialFriend.FIRST_TRICK
                ? "초구 프렌드로 사이드 상위를 빼는 준비 계획을 실행합니다."
                : "준비 계획의 초구 카드로 지정 프렌드를 찾습니다.", true));
  }

  /**
   * 주공이 초구 물패로 지정한 마이티를 부르면 탐색 전에 그 구를 확보합니다.
   */
  private static Optional<PlayDecision> openingMightyResponse(
      View view, PlayFacts facts, List<Action> legal) {
    if (view.role() != Role.FRIEND
        || !view.trickNumber().isFirst()
        || view.trick().isEmpty()
        || !view.trick().get(0).seat().equals(view.context().declarer())
        || !(view.trick().get(0).action() instanceof StandardPlay lead)
        || !(view.friendSelection() instanceof CardFriend friend)
        || !friend.card().equals(Rules.mighty(view.contract().trump()))) {
      return Optional.empty();
    }
    // The called Mighty is the only higher diamond/spade honor in this line.
    // Do not spend it to protect an ordinary master against a merely possible ruff.
    // A ruff already on the table or a forced Mighty stays with the existing response.
    if (view.contract().trump() != Trump.NO_TRUMP
        && friend.card() instanceof StandardCard mighty && lead.card().suit() == mighty.suit()
        && lead.card().rank() == Rank.KING
        && facts.currentWinner().filter(w -> w.equals(view.trick().get(0))).isPresent()) {
      var ordinary = PlaySupport.ordinary(legal, view).stream()
          .filter(a -> !facts.winningActions().contains(a)).toList();
      if (!ordinary.isEmpty()) return Optional.of(new PlayDecision(
          PlaySupport.cheapest(ordinary, view), "Preserve the called Mighty below a winning allied master.", true));
    }
    if (lead.card().points() > 0
        && (view.contract().trump() == Trump.NO_TRUMP
        || view.contract().trump().matches(lead.card().suit())
        || lead.card().rank() == mighty.model.Rank.ACE
        || facts.allyWinning() && facts.isSecured(facts.currentWinner().orElseThrow()))) {
      return Optional.empty();
    }
    var mighty = legal.stream().filter(action -> action.card().equals(friend.card())).findFirst();
    if (mighty.isEmpty()) {
      return Optional.empty();
    }
    // 막자리 확정 간과 점수가 없는 초구의 지원 간을 구분한다.
    var cheapRuff = PlaySupport.ordinary(legal, view).stream()
        .filter(facts.winningActions()::contains)
        .filter(a -> view.contract().trump().matches(((StandardCard) a.card()).suit()))
        .filter(a -> a.card().points() == 0)
        .filter(a -> facts.isSecured(new PublicPlay(view.self(), a))
            || view.trick().stream().allMatch(p -> p.action().card().points() == 0)
                && view.trick().size() == 1)
        .min(java.util.Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()));
    if (cheapRuff.isPresent()) {
      return Optional.of(new PlayDecision(cheapRuff.get(), "낮은 기루로 초구를 지원하고 마이티를 남깁니다.", true));
    }
    var ordinaryAce = ordinaryOpeningWinner(view, facts, legal, lead, friend);
    if (ordinaryAce.isPresent()) {
      var ordinary =
          facts
              .resources()
              .collectEquivalentPoint(
                  new PlayDecision(ordinaryAce.get(), "일반 카드로 요청한 초구 승리가 확보되어 마이티는 다음 구에 남깁니다."),
                  legal);
      return Optional.of(new PlayDecision(ordinary.action(), ordinary.reason(), true));
    }
    return mighty.map(action -> new PlayDecision(action, "주공의 초구 마이티 호출에 응답해 선을 확보합니다."));
  }

  private static Optional<Action> ordinaryOpeningWinner(
      View view, PlayFacts facts, List<Action> legal, StandardPlay lead, CardFriend friend) {
    var trump = view.contract().trump();
    if (trump == Trump.NO_TRUMP || trump.matches(lead.card().suit())) {
      return Optional.empty();
    }
    return facts.winningActions().stream()
        .filter(legal::contains)
        .filter(
            action ->
                action.card() instanceof StandardCard card
                    && card.suit() == lead.card().suit()
                    && !card.equals(friend.card()))
        .filter(action -> ((StandardCard) action.card()).rank() == Rank.ACE
            || facts.isSecured(new PublicPlay(view.self(), action)))
        .min(java.util.Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()));
  }

  private Optional<PlayDecision> spreadTopLead(View view, PlayFacts facts, List<Action> legal) {
    return declarerStrategy
        .spreadTopLead(view, facts, legal)
        .map(decision -> finishDecision(decision, view, facts, legal));
  }

  private static void checkCancellation() {
    if (Thread.currentThread().isInterrupted()) {
      throw new CancellationException();
    }
  }

  private PlayDecision usualDecision(View view, PlayFacts facts, List<Action> legal) {
    return usualDecision(view, facts, legal, true);
  }

  private PlayDecision usualDecision(
      View view, PlayFacts facts, List<Action> legal, boolean planOpposition) {
    if (JokerCallPlan.openingCallFriendMayDiscardJoker(view, facts)) {
      var joker = legal.stream().filter(action -> action.card() instanceof Joker).findFirst();
      if (joker.isPresent()) {
        return new PlayDecision(joker.get(), "주공의 2구 콜에 지정 카드로 응답할 수 있게 초구에 조커를 버립니다.");
      }
    }
    if (view.role() == Role.DECLARER
        && facts.allyWinning()
        && !view.trick().isEmpty()
        && view.trick().get(0).action() instanceof JokerLead lead
        && !view.contract().trump().matches(facts.conditions().leadSuit())
        && facts.currentWinner().orElseThrow().action().equals(lead)
        && facts.isSecured(facts.currentWinner().orElseThrow())) {
      var withoutMighty =
          legal.stream()
              .filter(action -> !action.card().equals(Rules.mighty(view.contract().trump())))
              .toList();
      if (!withoutMighty.isEmpty()) {
        var protectedLead = FollowStrategy.protectAlly(view, facts, withoutMighty);
        if (protectedLead.isPresent()) {
          return finishDecision(protectedLead.get(), view, facts, legal);
        }
      }
    }
    if (view.role() == Role.OPPOSITION && !view.trick().isEmpty()) {
      var lastCapture = OppositionStrategy.lastJokerCapture(view, facts, legal);
      if (lastCapture.isPresent()) {
        return lastCapture.get();
      }
    }
    // 이 두 공통 특례는 기존처럼 역할 판단과 후처리보다 먼저 반환합니다.
    var expiry = JokerExpiry.choose(view, facts, legal);
    if (expiry.isPresent()) {
      return expiry.get();
    }
    var firstFriend = FirstFriendStrategy.choose(view, facts, legal);
    if (firstFriend.isPresent()) {
      return finishDecision(firstFriend.get(), view, facts, legal);
    }
    if (view.role() == Role.OPPOSITION && !view.trick().isEmpty()) {
      var securedTrumpJoker = mighty.ai.play.opposition.OppositionStrategy.securedTrumpJokerFollow(
          view, facts, legal);
      if (securedTrumpJoker.isPresent()) {
        return securedTrumpJoker.get();
      }
    }
    var sideReturn = view.role() == Role.DECLARER
        ? declarerStrategy.plannedSideReturn(view, facts, legal) : Optional.<PlayDecision>empty();
    var decision = sideReturn.orElseGet(() -> chooseRole(view, facts, legal, planOpposition));
    if (sideReturn.isEmpty()) {
      decision = TurnTrace.changed(view, "조커 자원 보호", decision,
          facts.resources().protectiveJoker(legal, decision).orElse(decision));
    }
    var recovery = ControlRecoveryPlan.choose(view, facts, legal);
    if (recovery.isPresent() && !recovery.get().action().equals(decision.action())) {
      decision = TurnTrace.changed(view, "회수 계획", decision, recovery.get());
    }
    return finishDecision(decision, view, facts, legal);
  }

  /**
   * 전략 응답의 우선순위와 관계없이 모든 실제 반환은 규칙상 합법이어야 합니다.
   */
  private static PlayDecision validate(PlayFacts facts, PlayDecision decision) {
    if (!facts.legalActions().contains(decision.action())) {
      throw new IllegalStateException("정책이 규칙상 불법 행동을 반환했습니다.");
    }
    return decision;
  }

  /**
   * 게임 규칙상의 합법 수와 전략상 보존을 적용한 후보를 구분합니다.
   */
  private List<Action> policyCandidates(View view, PlayFacts facts) {
    List<Action> legal = facts.legalActions();
    if (view.trickNumber().isFirst()
        && view.hand().contains(Joker.INSTANCE)
        && !JokerCallPlan.openingCallFriendMayDiscardJoker(view, facts)) {
      var ordinary = legal.stream().filter(action -> !(action.card() instanceof Joker)).toList();
      if (!ordinary.isEmpty()) {
        legal = ordinary;
      }
    }
    if (view.role() == Role.FRIEND && view.trick().isEmpty()) {
      legal = FriendStrategy.leadCandidates(view, facts, legal);
    }
    // 마이티 문양의 K는 일반 탑이다. 아직 주공이 이기고 있으면 회수 수단을 남긴다.
    var mightyCard = Rules.mighty(view.contract().trump());
    if (view.role() == Role.FRIEND && view.trickNumber().isFirst()
        && view.contract().trump() != Trump.NO_TRUMP && !view.trick().isEmpty()
        && view.friendSelection().equals(new CardFriend(mightyCard))
        && view.trick().get(0).seat().equals(view.context().declarer())
        && view.trick().get(0).action().card() instanceof StandardCard lead
        && lead.suit() == mightyCard.suit() && lead.rank() == mighty.model.Rank.KING
        && facts.allyWinning()) {
      var follows = legal.stream().filter(a -> a.card() instanceof StandardCard c
          && c.suit() == lead.suit() && !c.equals(mightyCard)).toList();
      if (!follows.isEmpty()) {
        legal = follows;
      }
    }
    if (view.role() == Role.FRIEND && view.contract().trump() == Trump.NO_TRUMP) {
      List<Action> withoutCall =
          legal.stream()
              .filter(action -> !(action instanceof StandardPlay play) || !play.call())
              .toList();
      if (!withoutCall.isEmpty()) {
        legal = withoutCall;
      }
    }
    // 보존 예외를 한 곳에서 합법 후보에 적용하여 역할별 9구 처리와 충돌하지 않게 합니다.
    if (FriendSupportIntent.preserveJoker(view, facts)) {
      var ordinary = legal.stream().filter(a -> !(a.card() instanceof Joker)).toList();
      if (!ordinary.isEmpty() && (view.trick().isEmpty() || facts.allyWinning())) {
        legal = ordinary;
      }
    }
    legal = TrumpRetention.withoutUndertrumps(view, facts, legal);
    if (view.role() == Role.OPPOSITION && !view.trick().isEmpty()) {
      return mighty.ai.play.opposition.OppositionStrategy.followCandidates(view, facts, legal);
    }
    var reserved = TrumpRetention.preserveTrumpUnderSecuredFriend(view, facts, legal);
    return preserveLosingDeclarerTrump(view, facts, reserved);
  }

  private static List<Action> preserveLosingDeclarerTrump(
      View view, PlayFacts facts, List<Action> legal) {
    var trump = view.contract().trump();
    if (view.role() != Role.DECLARER || trump == Trump.NO_TRUMP || view.trick().isEmpty()
        || view.trickNumber().isLast() || trump.matches(facts.conditions().leadSuit())
        || view.context().friendStatus() instanceof mighty.game.friend.UnrevealedFriend
        || facts.allyWinning()) return legal;
    var winner = facts.currentWinner().orElseThrow();
    if (!(winner.action().card() instanceof StandardCard high) || !trump.matches(high.suit())
        || high.equals(Rules.mighty(trump)) || !facts.isSecured(winner)) return legal;
    var ordinary = PlaySupport.ordinary(legal, view);
    var undertrumps = ordinary.stream().filter(action ->
        action instanceof StandardPlay play && !play.call()
            && trump.matches(play.card().suit()) && play.card().points() == 0
            && !facts.winningActions().contains(action)).toList();
    if (undertrumps.isEmpty()) return legal;
    var resources = facts.resources();
    var freeDiscards = ordinary.stream().filter(action ->
        action instanceof StandardPlay play && !play.call()
            && !trump.matches(play.card().suit()) && play.card().points() == 0
            && !play.card().equals(Rules.gun(trump)) && !facts.isSuitTop(play.card())
            && resources.controlLoss(action) == 0
            && !resources.independentDevelopment(play.card().suit(), play.card())).toList();
    if (freeDiscards.isEmpty()) return legal;
    // Keep a tradeoff in the search if throwing the side card exposes a later point.
    return legal.stream().filter(action -> !undertrumps.contains(action)
        || freeDiscards.stream().noneMatch(discard ->
            resources.forcedPointExposure(discard) <= resources.forcedPointExposure(action)))
        .toList();
  }

  // 같은 문양의 일반 탑으로도 선이 확정되면 다음 문양을 개발할 수단을 남긴다.
  private static PlayDecision preserveSpecialControls(
      View view, PlayFacts facts, List<Action> legal, PlayDecision proposed) {
    if (view.role() != Role.DECLARER || view.trick().isEmpty()
        || view.hand().size() <= 2 || !view.hand().contains(Joker.INSTANCE)
        || facts.conditions().jokerCalled()
        || !facts.winningActions().contains(proposed.action())) {
      return proposed;
    }
    var trump = view.contract().trump();
    // 노기루에서는 주력 문양에 마이티를 사용하는 계획을 유지한다.
    if (!(proposed.action().card() instanceof Joker)
        && (trump == Trump.NO_TRUMP || !proposed.action().card().equals(Rules.mighty(trump)))) {
      return proposed;
    }
    var suit = facts.conditions().leadSuit();
    if (suit == null || (trump != Trump.NO_TRUMP
        && (!trump.matches(suit) || facts.cards().outsideCount(suit) != 0))) {
      return proposed;
    }
    var ordinary = PlaySupport.ordinary(legal, view);
    for (var action : ordinary) {
      if (((StandardCard) action.card()).suit() == suit
          && facts.winningActions().contains(action) && facts.isSuitTop(action.card())
          && facts.isSecured(new PublicPlay(view.self(), action))) {
        return new PlayDecision(action, "일반 탑으로 선을 잡고 다음 문양 전개에 조커를 남깁니다.", true);
      }
    }
    return proposed;
  }

  /**
   * 역할은 판단 책임만 선택합니다. 역할 내부의 우선순위는 각 전략이 소유합니다.
   */
  private PlayDecision chooseRole(View view, PlayFacts facts, List<Action> legal, boolean planOpposition) {
    return switch (view.role()) {
      case DECLARER -> declarerStrategy.choose(view, facts, legal);
      case FRIEND -> friendStrategy.choose(view, facts, legal);
      case OPPOSITION -> oppositionStrategy.choose(view, facts, legal, planOpposition);
      default -> view.trick().isEmpty()
          ? LeadStrategy.choose(view, facts, legal)
          : FollowStrategy.choose(view, facts, legal);
    };
  }

  /**
   * 선택 후 안전 보정 → 연결 신호 → 후보 검증 → 추론 설명 순서를 유지합니다.
   */
  private PlayDecision finishDecision(
      PlayDecision decision, View view, PlayFacts facts, List<Action> legal) {
    if (view.role() == Role.DECLARER) {
      decision =
          TurnTrace.changed(
              view,
              "주공 선출 안전",
              decision,
              mighty.ai.play.declarer.DeclarerLeadSafety.apply(decision, view, facts, legal));
    }
    if (view.role() == Role.DECLARER) {
      decision =
          TurnTrace.changed(
              view,
              "개발 뒤 회수 자원 보존",
              decision,
              ControlRecoveryPlan.preserveDevelopmentRecovery(view, facts, legal, decision)
                  .orElse(decision));
    }
    decision = TurnTrace.changed(view, "노기루 주력 상위 소진 압박", decision,
        NoTrumpMainPressure.prefer(view, facts, legal, decision).orElse(decision));
    if (view.role() == Role.FRIEND && view.trick().isEmpty()) {
      var sweep = new TrumpControl(view, facts).sweepBeforeSide(decision.action(), legal);
      if (sweep.isPresent()) {
        decision =
            TurnTrace.changed(
                view,
                "기루 소모와 사이드 순서 비교",
                decision,
                new PlayDecision(sweep.get(), "사이드 반환 전에 일반 기루 탑으로 야당의 간 수단을 먼저 소모합니다."));
      }
    }
    var resources = facts.resources();
    decision =
        TurnTrace.changed(
            view, "제출 후 수비 자원 비교", decision, resources.preserveDiscardControls(decision, legal));
    decision =
        TurnTrace.changed(
            view, "점수 받침 보존", decision, resources.preservePointCover(decision, legal));
    decision =
        TurnTrace.changed(
            view, "간 이후 통제 보존", decision, resources.preserveRuffControls(decision, legal));
    decision =
        TurnTrace.changed(
            view, "연결 신호", decision, ConnectedCardSignal.apply(decision, view, facts, legal));
    decision =
        TurnTrace.changed(
            view, "동등 서열 점수 확보", decision, resources.collectEquivalentPoint(decision, legal));
    decision =
        TurnTrace.changed(
            view, "추가 점수 확보 비교", decision, resources.collectAdditionalPoint(decision, legal));
    if (view.role() == Role.OPPOSITION && !view.trick().isEmpty()) {
      decision =
          TurnTrace.changed(
              view,
              "야당 다음 구 자리",
              decision,
              mighty.ai.play.opposition.OppositionStrategy.refine(view, facts, legal, decision));
    }
    if (!legal.contains(decision.action())) {
      throw new IllegalStateException("전략 후보와 최종 선택 불일치 " + view.role() + " " + view.trickNumber()
          + " " + view.trick() + " " + legal + " " + decision.action());
    }
    // 주공의 보존 기루는 7~9구의 별도 검증에만 다시 넣습니다.
    var finishCandidates =
        view.role() == Role.DECLARER
            ? TrumpRetention.withoutUndertrumps(view, facts, facts.legalActions())
            : legal;
    var continuation = new TrickContinuation(view, facts);
    decision =
        TurnTrace.changed(
            view,
            "마지막 강제 제출 전개 비교",
            decision,
            continuation.compareForcedFinish(decision, finishCandidates));
    if (finishCandidates.size() > legal.size()) {
      decision =
          TurnTrace.changed(
              view, "야당의 남은 구 독점 전 점수 확보", decision,
              continuation.cashTrumpBeforeOpponentSweep(decision, finishCandidates));
    }
    // 내부 전개도 실제 반환과 같은 득점 기회 판단을 사용합니다.
    decision = TurnTrace.changed(view, "후속 통제와 현재 득점 비교", decision,
        ScoreOpportunity.compare(view, facts, legal, decision));
    decision = TurnTrace.changed(view, "미출 조커에 대비한 야당 콜 카드 보존", decision,
        JokerCallPlan.preserveOppositionCall(decision, view, facts, legal));
    var shortSeats = facts.cards().trumps().likelyShortSeats();
    if (!shortSeats.isEmpty()) {
      var original = decision;
      decision =
          new PlayDecision(
              decision.action(),
              decision.reason()
                  + " 공개 추론: 기루 A에 점수를 따른 자리 "
                  + shortSeats.stream().map(s -> s.index()).sorted().toList()
                  + "는 잔여 기루가 적을 가능성이 있습니다. 확정 무기루와는 구분합니다.");
      TurnTrace.inherit(original, decision);
    }
    return decision;
  }
}
