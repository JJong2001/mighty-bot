package mighty.ai.play.declarer;

import java.util.Arrays;
import java.util.Comparator;
import java.util.Optional;
import mighty.ai.play.BoardInference;
import mighty.ai.play.FollowStrategy;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlaySupport;
import mighty.ai.play.ScoreSupport;
import mighty.ai.play.SuitDevelopment;
import mighty.game.action.StandardPlay;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** 주공 후수의 반환 예외 → 동료 보호 → 회수 → 손실 관리 우선순위를 소유합니다. */
final class DeclarerFollowStrategy {

  private DeclarerFollowStrategy() {}

  /** 먼저 해당하는 판단을 채택합니다. 순서 변경은 구조 정리가 아니라 전략 변경입니다. */
  static PlayDecision choose(DeclarerPosition position) {
    var solo = NoTrumpOperations.oneLossSolo(position);
    if (solo.isPresent()) {
      return solo.get();
    }
    var tumble = TumbleNoTrumpPlay.follow(position);
    if (tumble.isPresent()) {
      return tumble.get();
    }
    var view = position.view();
    var facts = position.facts();
    var legal = position.legal();
    var extraWinner = HighNoTrumpPlay.shedOnExtraWinner(position);
    if (extraWinner.isPresent()) {
      return extraWinner.get();
    }
    var mainDevelopment = MightyReturnDevelopment.choose(position);
    if (mainDevelopment.isPresent()) return mainDevelopment.get();
    var mightyCandidate =
        facts.winningActions().stream()
            .filter(a -> a.card().equals(Rules.mighty(view.contract().trump())))
            .findFirst();
    if (mightyCandidate.isPresent()) {
      var recovery =
          mighty.ai.play.ControlRecoveryPlan.preserveDevelopmentRecovery(
              view, facts, legal, new PlayDecision(mightyCandidate.get(), "반환 회수 후보"));
      if (recovery.isPresent()) return recovery.get();
    }
    var longSuitReturn = NoTrumpOperations.recoverLongSuitJokerReturn(position);
    if (longSuitReturn.isPresent()) {
      return longSuitReturn.get();
    }
    var signal = HighNoTrumpPlay.follow(position);
    if (signal.isPresent()) {
      return signal.get();
    }
    var spread = SpreadNoTrumpPlay.followAfterSideTops(position);
    if (spread.isPresent()) {
      return spread.get();
    }
    var primaryReturn = NoTrumpOperations.recoverPrimaryReturn(position);
    if (primaryReturn.isPresent()) {
      return primaryReturn.get();
    }
    var mightyReturn = NoTrumpOperations.mightyOnOpeningFriendReturn(position);
    if (mightyReturn.isPresent()) {
      return mightyReturn.get();
    }
    var sideReturn = DeclarerFollowStrategy.recoverSideReturn(position);
    if (sideReturn.isPresent()) {
      return sideReturn.get();
    }
    // 반환의 개발 기회는 일반 카드끼리 동등한 압박인지 판단하기 전에 비교합니다.
    var development =
        mighty.ai.play.SuitDevelopment.analyze(view, facts, facts.conditions().leadSuit());
    if (development.canDevelop()) {
      var recovery = recoverTrumpReturn(position);
      if (recovery.isPresent() && recovery.get().action().card() instanceof Joker)
        return recovery.get();
    }
    var equivalent = mighty.ai.play.EquivalentPressure.pass(view, facts, legal);
    if (equivalent.isPresent()) {
      return equivalent.get();
    }
    var repeatedReturn = recoverRepeatedSideReturn(position);
    if (repeatedReturn.isPresent()) {
      return repeatedReturn.get();
    }
    var splitReturn = NoTrumpOperations.recoverSplitReturn(position);
    if (splitReturn.isPresent()) {
      return splitReturn.get();
    }
    // 개인 회수 계획보다 공통 동료 탑카 보호가 먼저입니다.
    var protectedAlly = FollowStrategy.protectAlly(view, facts, legal);
    if (protectedAlly.isPresent()) {
      return protectedAlly.get();
    }
    var control = preserveTrumpControl(position);
    if (control.isPresent()) {
      return control.get();
    }
    var mainSuitRecovery = recoverMainSuitWithMighty(position);
    if (mainSuitRecovery.isPresent()) {
      return mainSuitRecovery.get();
    }
    var regain = NoTrumpOperations.regain(position);
    if (regain.isPresent()) {
      return regain.get();
    }
    if (position.calls(Joker.INSTANCE)) {
      var ruff = mighty.ai.play.RuffPlan.choose(view, facts, legal);
      if (ruff.isPresent()) {
        return new PlayDecision(ruff.get(), "간으로 선을 잡아 아직 나오지 않은 조커 프렌드를 찾을 기회를 만듭니다.");
      }
    }
    var urgent = DeclarerShedding.preventLargeLoss(position);
    if (urgent.isPresent()) {
      return urgent.get();
    }
    var shedding = DeclarerShedding.choose(position);
    if (shedding.isPresent()) {
      return shedding.get();
    }
    return recoverTrumpReturn(position).orElseGet(() -> FollowStrategy.choose(view, facts, legal));
  }

  /** 공개 반환과 자기 부기루의 상위를 읽어 일반 카드, 마이티, 조커를 함께 비교합니다. */
  static Optional<PlayDecision> plannedSideReturn(DeclarerPosition position) {
    var view = position.view();
    if (view.contract().trump() == Trump.NO_TRUMP || view.trick().isEmpty()) return Optional.empty();
    var facts = position.facts();
    var suit = facts.conditions().leadSuit();
    var trump = view.contract().trump();
    var leader = view.trick().get(0).seat();
    if (trump.matches(suit) || !facts.teams().isAlly(leader)) return Optional.empty();

    var winning = facts.winningActions().stream().filter(position.legal()::contains).toList();
    var mightyCard = Rules.mighty(trump);
    var mighty = winning.stream().filter(action -> action.card().equals(mightyCard)).findFirst();
    if (mighty.isEmpty() || winning.stream().noneMatch(action -> action.card() instanceof Joker))
      return Optional.empty();

    var development = SuitDevelopment.analyze(view, facts, suit);
    var winner = facts.currentWinner().orElseThrow();
    boolean promotesNow = winner.action().card() instanceof StandardCard blocker
        && blocker.suit() == suit
        && development.held().stream().findFirst().filter(top ->
            blocker.rank().value() > top.rank().value() && facts.isSuitTop(top)).isPresent();
    boolean requested = view.context().history().stream().anyMatch(trick ->
        trick.leader().equals(view.self()) && trick.winner().equals(leader)
            && trick.cards().get(0).action() instanceof StandardPlay lead
            && !lead.call() && !lead.card().equals(mightyCard) && lead.card().suit() == suit);
    if (!requested && !promotesNow && !development.canDevelop()) return Optional.empty();

    if (facts.allyWinning() && facts.isSecured(winner)) {
      var passing = facts.passingActions(position.ordinary());
      if (!passing.isEmpty()) {
        var support = FollowStrategy.protectAlly(view, facts, position.legal()).orElseThrow();
        return Optional.of(new PlayDecision(support.action(), support.reason(), true));
      }
    }

    var ordinary = PlaySupport.ordinary(winning, view).stream()
        .filter(action -> facts.isSecured(new PublicPlay(view.self(), action))).toList();
    if (!ordinary.isEmpty()) {
      return Optional.of(new PlayDecision(PlaySupport.cheapest(ordinary, view),
          "일반 카드로 반환의 선을 되찾고 마이티와 조커를 남깁니다.", true));
    }

    boolean canDirectMightyHere = mightyCard.suit() == suit;
    boolean jokerCanOpenUsefulSuit = view.trickNumber().value() < 9
        && (position.enemiesMayHaveTrump() || new DeclarerPlan(position).developments().stream()
            .anyMatch(plan -> plan.suit() != suit && plan.canDevelop()));
    boolean worthTakingLead = promotesNow || ScoreSupport.lossWouldDefeatContract(view, facts)
        || requested && (!canDirectMightyHere || facts.trickPoints() > 0)
        || development.canDevelop() && facts.trickPoints() > 0;
    if (!worthTakingLead || !jokerCanOpenUsefulSuit) return Optional.empty();

    return Optional.of(new PlayDecision(mighty.get(),
        "반환된 부기루를 마이티로 잡아 선을 되찾고, 다음 문양을 지정할 조커를 남깁니다.", true));
  }
  /** 주력 탑이 마이티의 다음 회수 1구를 대신할 때, 상위가 먼저 빠지는 기대 이득을 봅니다. */
  private static Optional<PlayDecision> recoverMainSuitWithMighty(DeclarerPosition position) {
    var view = position.view();
    var facts = position.facts();
    var mighty = Rules.mighty(view.contract().trump());
    if (facts.trickPoints() == 0
        || !view.hand().contains(mighty)
        || facts.allyWinning() && facts.isSecured(facts.currentWinner().orElseThrow())) {
      return Optional.empty();
    }
    Suit primary = position.primarySuit();
    if (facts.conditions().leadSuit() != primary) {
      return Optional.empty();
    }
    // 주공은 자기 패를 아니까 공개 신호가 없어도 가장 긴 일반 문양을 주력으로 평가합니다.
    long primaryLength = position.initialLength(primary) - (mighty.suit() == primary ? 1 : 0);
    boolean clearPrimary =
        Arrays.stream(Suit.values())
            .filter(suit -> suit != primary)
            .noneMatch(
                suit ->
                    position.initialLength(suit) - (mighty.suit() == suit ? 1 : 0)
                        >= primaryLength);
    if (!clearPrimary && !facts.declarerSuits().assess(primary).operating()) {
      return Optional.empty();
    }
    var mightyAction =
        facts.winningActions().stream().filter(action -> action.card().equals(mighty)).findFirst();
    var ordinary =
        position.inSuit(primary).stream()
            .filter(facts.winningActions()::contains)
            .filter(action -> facts.isSecured(new PublicPlay(view.self(), action)))
            .max(Comparator.comparingInt(action -> ((StandardCard) action.card()).rank().value()));
    if (mightyAction.isEmpty() || ordinary.isEmpty()) {
      return Optional.empty();
    }
    var preserveMighty =
        facts.board().planAfter(view, ordinary.get(), primary).mainSuitMightyOutlook();
    var spendMighty =
        facts.board().planAfter(view, mightyAction.get(), primary).mainSuitMightyOutlook();
    // 두 후보가 확보하는 지금 구와 이후 확정 회수 카드는 같다.
    // 상위가 계속 남을 때의 회수 위험까지 뺀 승격 기대가 양수일 때만 마이티를 먼저 씁니다.
    if (preserveMighty.isEmpty() || spendMighty.isEmpty()) {
      return Optional.empty();
    }
    var withoutMighty = spendMighty.get();
    var withMighty = preserveMighty.get();
    double pointGain =
        withoutMighty.expectedPromotionPoints() - withMighty.expectedPromotionPoints();
    if (pointGain < 0
        || (pointGain == 0
            && withoutMighty.expectedPromotionTricks() <= withMighty.expectedPromotionTricks())) {
      return Optional.empty();
    }
    return Optional.of(
        new PlayDecision(mightyAction.get(), "마이티로 주력의 선을 받고 일반 탑으로 외부 상위를 한 번 더 뺄 기대가 높습니다."));
  }

  /** 프렌드의 물패 반환은 안전한 사이드 탑카로 받아 주공이 선을 가져옵니다. */
  static Optional<PlayDecision> recoverSideReturn(DeclarerPosition position) {
    var view = position.view();
    var facts = position.facts();
    var lead = view.trick().get(0);
    if (view.contract().trump() == Trump.NO_TRUMP
        || view.contract().trump().matches(facts.conditions().leadSuit())
        || !facts.teams().isAlly(lead.seat())
        || !(lead.action().card() instanceof StandardCard card)
        || card.points() > 0
        || facts.isSuitTop(card)) {
      return Optional.empty();
    }
    if (position.enemiesMayHaveTrump()) {
      return Optional.empty();
    }
    var winner = facts.currentWinner().orElseThrow();
    if (!winner.seat().equals(lead.seat()) && facts.allyWinning()) {
      return Optional.empty();
    }
    return mighty.ai.play.PlaySupport.ordinary(facts.winningActions(), view).stream()
        .filter(action -> ((StandardCard) action.card()).suit() == facts.conditions().leadSuit())
        .filter(action -> facts.isSecured(new PublicPlay(view.self(), action)))
        .max(Comparator.comparingInt(action -> ((StandardCard) action.card()).rank().value()))
        .map(action -> new PlayDecision(action, "프렌드의 물패 반환을 안전한 사이드 탑카로 회수합니다."));
  }

  private static Optional<PlayDecision> recoverTrumpReturn(DeclarerPosition position) {
    var view = position.view();
    var facts = position.facts();
    var leader = view.trick().get(0);
    boolean friendReturning = facts.teams().isAlly(leader.seat());
    boolean trumpLead = view.contract().trump().matches(facts.conditions().leadSuit());
    var mighty =
        position.legal().stream()
            .filter(action -> action.card().equals(Rules.mighty(view.contract().trump())))
            .findFirst();
    // 탑카 보호를 통과한 낮은 친구 기루만 회수합니다. 미출현 조커 자체는 사용 근거가 아닙니다.
    if (friendReturning
        && trumpLead
        && mighty.isPresent()
        && !facts.isSuitTop(facts.currentWinner().orElseThrow().action().card())) {
      return Optional.of(new PlayDecision(mighty.get(), "친구의 낮은 기루 반환을 마이티로 회수해 기루 장수와 선을 확보합니다."));
    }
    if (friendReturning && trumpLead) {
      var ordinary =
          facts.winningActions().stream()
              .filter(
                  action ->
                      action.card() instanceof StandardCard card
                          && view.contract().trump().matches(card.suit()))
              .toList();
      var tops =
          ordinary.stream()
              .filter(
                  action ->
                      facts.isSuitTop(action.card())
                          || facts.isSecured(new PublicPlay(view.self(), action)))
              .toList();
      // 일반 기루가 뒤 상위에 막히면 조커로 선을 확보하고 자기 점수 기루를 남깁니다.
      if (mighty.isEmpty()
          && tops.isEmpty()
          && !ordinary.isEmpty()
          && ordinary.stream()
              .noneMatch(action -> facts.isSecured(new PublicPlay(view.self(), action)))) {
        var joker =
            facts.winningActions().stream()
                .filter(position.legal()::contains)
                .filter(action -> action.card() instanceof Joker)
                .filter(
                    action ->
                        facts.board().planAfter(view, action).leadProspect()
                            == BoardInference.LeadProspect.OWN_SIDE)
                .findFirst();
        if (joker.isPresent()) {
          return Optional.of(
              new PlayDecision(joker.get(), "친구의 기루 반환을 조커로 잡고 뒤 상위에 점수 기루를 내주지 않습니다."));
        }
      }
      if (mighty.isEmpty()
          && tops.isEmpty()
          && ordinary.stream().anyMatch(a -> a.card().points() > 0)) {
        var low = position.trumps().stream().filter(a -> a.card().points() == 0).toList();
        if (!low.isEmpty()) {
          int leading =
              Rules.strength(
                  facts.currentWinner().orElseThrow().action().card(), facts.conditions());
          var probe =
              low.stream()
                  .filter(facts.winningActions()::contains)
                  .filter(
                      action -> {
                        int strength = Rules.strength(action.card(), facts.conditions());
                        return facts.cards().trumps().outside().stream()
                            .anyMatch(
                                card -> {
                                  int outside = Rules.strength(card, facts.conditions());
                                  return leading < outside
                                      && outside < strength
                                      && facts.remainingSeats().stream()
                                          .filter(seat -> !facts.teams().isAlly(seat))
                                          .anyMatch(
                                              facts.locations().possibleHolders(card)::contains);
                                });
                      })
                  .min(
                      Comparator.comparingInt(
                          action -> ((StandardCard) action.card()).rank().value()));
          if (probe.isPresent()) {
            return Optional.of(
                new PlayDecision(probe.get(), "점수를 내지 않고 앞 기루를 넘겨 뒤 상대의 중간 기루를 막습니다."));
          }
          return Optional.of(
              new PlayDecision(
                  PlaySupport.cheapest(low, view), "뒤의 상위 기루에 점수를 내주지 않도록 낮은 기루로 따릅니다."));
        }
      }
      var winning =
          mighty.isPresent()
              ? mighty
              : !tops.isEmpty()
                  ? tops.stream()
                      .min(
                          Comparator.comparingInt(
                              action -> ((StandardCard) action.card()).rank().value()))
                  : ordinary.stream()
                      .max(
                          Comparator.comparingInt(
                              action -> ((StandardCard) action.card()).rank().value()));
      if (winning.isPresent()) {
        return Optional.of(
            new PlayDecision(winning.get(), "친구의 기루 반환에서 실제 야당이 앞서므로 기루 승리 카드로 선을 회수합니다."));
      }
    }
    return new DeclarerPlan(position).follow();
  }

  /** 무기루 친구의 반복 사이드 반환에서 마이티로 간을 막고 A를 남기는 기존 예외입니다. */
  private static Optional<PlayDecision> recoverRepeatedSideReturn(DeclarerPosition position) {
    var view = position.view();
    var facts = position.facts();
    var legal = position.legal();
    var leader = view.trick().get(0);
    if (view.contract().trump() != Trump.NO_TRUMP
        && facts.teams().isAlly(leader.seat())
        && !view.contract().trump().matches(facts.conditions().leadSuit())
        && (facts
                .cards()
                .isVoid(
                    leader.seat(),
                    Arrays.stream(Suit.values())
                        .filter(view.contract().trump()::matches)
                        .findFirst()
                        .orElse(facts.conditions().leadSuit()))
            || !facts.isSuitTop(leader.action().card()))
        && !(facts.allyWinning()
            && facts.isSuitTop(facts.currentWinner().orElseThrow().action().card()))
        && view.context().history().stream()
            .anyMatch(
                t ->
                    Rules.conditionsFor(
                                view.contract().trump(), t.number(), t.cards().get(0).action())
                            .leadSuit()
                        == facts.conditions().leadSuit())) {
      var mightyAction =
          legal.stream()
              .filter(a -> a.card().equals(Rules.mighty(view.contract().trump())))
              .filter(facts.winningActions()::contains)
              .findFirst();
      if (mightyAction.isPresent()) {
        var safe = PlaySupport.ordinary(legal, view).stream()
            .filter(facts.winningActions()::contains)
            .filter(a -> facts.isSecured(new PublicPlay(view.self(), a)))
            .toList();
        if (!safe.isEmpty()) {
          return Optional.of(new PlayDecision(PlaySupport.cheapest(safe, view),
              "반복 반환에서 일반패로 승리가 확정되어 마이티를 남깁니다."));
        }
        return Optional.of(
            new PlayDecision(
                mightyAction.get(), "반복 사이드 반환을 일반패로 확보할 수 없어 마이티로 회수합니다."));
      }
    }
    return Optional.empty();
  }

  /** 작은 실점을 피하려 유일한 상위 통제권을 내주지 않습니다. */
  private static Optional<PlayDecision> preserveTrumpControl(DeclarerPosition position) {
    var view = position.view();
    var facts = position.facts();
    if (!view.contract().trump().matches(facts.conditions().leadSuit())
        || facts.allyWinning()
        || !facts.remainingSeats().isEmpty()
        || facts.trickPoints() > 1
        || mighty.ai.play.ScoreSupport.lossWouldDefeatContract(view, facts)) {
      return Optional.empty();
    }
    var ordinary = position.trumps();
    if (ordinary.size() < 3) {
      return Optional.empty();
    }
    var top =
        ordinary.stream()
            .filter(a -> facts.isSuitTop(a.card()))
            .filter(facts.winningActions()::contains)
            .findFirst();
    if (top.isEmpty()) {
      return Optional.empty();
    }
    int next =
        ordinary.stream()
            .filter(a -> !a.equals(top.get()))
            .mapToInt(a -> ((StandardCard) a.card()).rank().value())
            .max()
            .orElse(0);
    long blockers =
        facts.cards().trumps().outside().stream().filter(c -> c.rank().value() > next).count();
    if (blockers < 2) {
      return Optional.empty();
    }
    return facts.passingActions(ordinary).stream()
        .filter(a -> a.card().points() == 0)
        .min(Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()))
        .map(a -> new PlayDecision(a, "작은 기루 실점은 흘리고 여러 외부 상위를 견제할 유일한 통제권을 남깁니다."));
  }
}
