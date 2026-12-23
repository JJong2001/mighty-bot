package mighty.ai.play.opposition;

import java.util.*;
import java.util.Optional;
import mighty.ai.play.*;
import mighty.game.action.*;
import mighty.game.friend.CardFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.*;

/** 야당의 기루 압박·장수 수비와 점수 지원을 전용 우선순위로 처리합니다. */
final class OppositionFollowStrategy {

  static PlayDecision choose(View view, PlayFacts facts, List<Action> legal, boolean planAttack) {
    var closingRuff = ContractFailurePressure.closeWithWinningRuff(view, facts, legal);
    if (closingRuff.isPresent()) return closingRuff.get();
    var closingFeed = ContractFailurePressure.supportWinningRuff(view, facts, legal);
    if (closingFeed.isPresent()) return closingFeed.get();
    var rearRuff = protectAgainstRearFriend(view, facts, legal);
    if (rearRuff.isPresent()) return rearRuff.get();
    var inferredSupport = OppositionSupport.feedInferredTrumpControl(view, facts, legal);
    if (inferredSupport.isPresent()) return inferredSupport.get();
    var connected = OppositionTrumpFollow.connectedControl(view, facts, legal);
    if (connected.isPresent()) return connected.get();
    var supportOnYield = OppositionSupport.feedOnDeclarerYield(view, facts, legal);
    if (supportOnYield.isPresent()) return supportOnYield.get();
    var continuation = new TrickContinuation(view, facts);
    if (ScoreSupport.decisive(view, facts, legal).isEmpty()) {
      var points =
          PlaySupport.ordinary(legal, view).stream().filter(a -> a.card().points() > 0).toList();
      if (!points.isEmpty()
          && points.stream()
              .allMatch(a -> continuation.spendsLastPointGuard((StandardCard) a.card()))) {
        var low =
            facts.passingActions(PlaySupport.ordinary(legal, view)).stream()
                .filter(a -> a.card().points() == 0)
                .toList();
        if (!low.isEmpty()) {
          // Do not spend the catcher just because a public overtake is possible.
          // Compare the actual guarantee of closing the contract first.
          if (planAttack && !facts.isAllyTrickSecured()) {
            var closing = OppositionAttackPlan.secureSet(view, facts, points);
            if (closing.isPresent()) return closing.get();
          }
          return new PlayDecision(
              PlaySupport.cheapest(low, view),
              "동료가 이미 확보 중인 점수에 마지막 탑까지 겹치지 않고 주공의 다음 점수 카드를 막습니다.", true);
        }
      }
    }
    if (!view.hand().contains(Joker.INSTANCE) && facts.trickPoints() > 0
        && ContractFailurePressure.pointsToDefeat(view, facts) == facts.trickPoints() + 1) {
      var decisiveJokerFeed = OppositionJokerPressure.choose(view, facts, legal);
      if (decisiveJokerFeed.isPresent()) return decisiveJokerFeed.get();
    }
    var defense = OppositionPressure.preserveOperatingDefense(view, facts, legal);
    if (defense.isPresent()) {
      return defense.get();
    }
    var specialAttack = chooseSpecialAttack(view, facts, legal);
    if (specialAttack.isPresent()) {
      return specialAttack.get();
    }
    var jokerSupport = OppositionSupport.feedSecuredJoker(view, facts, legal);
    if (jokerSupport.isPresent()) {
      return jokerSupport.get();
    }
    var lowLeadAttack = OppositionPointCapture.attackLowLead(view, facts);
    if (lowLeadAttack.isPresent()) {
      return lowLeadAttack.get();
    }
    var decisive = ScoreSupport.decisive(view, facts, legal);
    if (decisive.isPresent()) {
      if (decisive.get().card().points() == 0) {
        return new PlayDecision(decisive.get(), "탑 기루를 남겨도 공약 실패가 확정되어 이후 점수 구를 노립니다.");
      }
      return new PlayDecision(decisive.get(), "현재 성패와 남은 공격 기회를 고려해 확보된 야당 승리에 점수를 지원합니다.");
    }
    var failurePressure = ContractFailurePressure.follow(view, facts, legal);
    if (failurePressure.isPresent()) {
      return failurePressure.get();
    }
    var securedSide = OppositionRuffTiming.keepSecuredSide(view, facts, legal);
    if (securedSide.isPresent()) {
      return securedSide.get();
    }
    var vulnerableRuff = OppositionRuffTiming.beforeTrumpDraw(view, facts, legal);
    if (vulnerableRuff.isPresent()) return vulnerableRuff.get();
    var openingPressure = OppositionPressure.choose(view, facts, legal);
    if (openingPressure.isPresent()) {
      return openingPressure.get();
    }
    boolean declarerDiscarded = facts.discardedOffSuit(view.context().declarer());
    if (declarerDiscarded) {
      var support = OppositionSupport.choose(view, facts, legal);
      if (support.isPresent()) {
        return support.get();
      }
    }
    var pointCapture = OppositionPointCapture.choose(view, facts, legal);
    if (pointCapture.isPresent()) {
      return pointCapture.get();
    }
    var deferredRuff = OppositionRuffTiming.choose(view, facts, legal);
    if (deferredRuff.isPresent()) {
      return deferredRuff.get();
    }
    if (!facts.allyWinning() && !view.contract().trump().matches(facts.conditions().leadSuit())) {
      List<Action> winners = PlaySupport.ordinary(facts.winningActions(), view).stream()
          .filter(legal::contains).toList();
      if (!winners.isEmpty()) {
        var chosen =
            RuffPlan.choose(view, facts, winners)
                .orElseGet(() -> PlaySupport.cheapest(winners, view));
        var securedReturn = OppositionPointCapture.secureFriendReturn(view, facts, winners, chosen);
        if (securedReturn.isPresent()) {
          return securedReturn.get();
        }
        if (planAttack) {
          if (chosen.card() instanceof StandardCard side && side.suit() == facts.conditions().leadSuit()
              && new DeclarerPressure(view, facts).defense(side)) {
            var set = OppositionAttackPlan.secureSet(view, facts, winners);
            if (set.isPresent()) return set.get();
          }
          var yield = OppositionAttackPlan.yieldToAlly(view, facts, legal, chosen);
          if (yield.isPresent()) return yield.get();
        }
        var retained = OppositionRuffTiming.retainTrumpPair(view, facts, legal, winners, chosen);
        if (retained.isPresent()) {
          return retained.get();
        }
        var pressure = OppositionPressure.shortSideFollow(view, facts, legal, chosen);
        if (pressure.isPresent()) return pressure.get();
        return OppositionSupport.investInsteadOfCheapOvertake(view, facts, winners, chosen)
            .orElseGet(
                () -> new PlayDecision(chosen, "문양과 숫자에 관계없이 여당의 현재 선두를 최소 일반 승리 카드로 공격합니다."));
      }
    }
    var feed = OppositionSupport.choose(view, facts, legal);
    if (feed.isPresent()) {
      return feed.get();
    }
    if (view.contract().trump().matches(facts.conditions().leadSuit())) {
      return OppositionTrumpFollow.choose(view, facts, legal);
    }
    return FollowStrategy.choose(view, facts, legal);
  }

  private static Optional<PlayDecision> protectAgainstRearFriend(
      View view, PlayFacts facts, List<Action> legal) {
    var trump = view.contract().trump();
    if (trump == Trump.NO_TRUMP || !facts.allyWinning() || facts.isAllyTrickSecured()
        || facts.remainingSeats().size() != 1
        || facts.teams().friendSeat().filter(facts.remainingSeats()::contains).isEmpty()
        || facts.cards().trumps().own().size() < 2) return Optional.empty();
    var lead = facts.conditions().leadSuit();
    var winner = facts.currentWinner().orElseThrow().action().card();
    if (!(winner instanceof StandardCard card) || card.suit() != lead || trump.matches(lead)
        || facts.cards().isVoid(facts.remainingSeats().get(0), lead)
        || facts.cards().outsideCards(lead).stream().anyMatch(c -> c.rank().value() < card.rank().value()))
      return Optional.empty();
    return facts.winningActions().stream().filter(legal::contains)
        .filter(a -> a.card() instanceof StandardCard c && trump.matches(c.suit()) && c.points() == 0)
        .min(Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()))
        .map(a -> new PlayDecision(a, "막자리 프렌드가 따라내면 동료를 넘으므로 낮은 간으로 막습니다.", true));
  }

  /** 공통 기한 판단을 통과한 뒤 마이티 소모와 조커 공격의 가치를 판단합니다. */
  private static Optional<PlayDecision> chooseSpecialAttack(
      View view, PlayFacts facts, List<Action> legal) {
    var winner = facts.currentWinner().orElseThrow();
    var mighty = Rules.mighty(view.contract().trump());
    boolean mightyCanOvertake =
        view.hand().contains(Joker.INSTANCE)
            && facts.remainingSeats().stream()
                .anyMatch(facts.locations().possibleHolders(mighty)::contains);
    if (!facts.allyWinning()) {
      boolean mightyFriend =
          view.friendSelection() instanceof CardFriend f
              && f.card().equals(Rules.mighty(view.contract().trump()));
      if (mightyFriend
          && winner.seat().equals(view.context().declarer())
          && winner.action().card() instanceof StandardCard current
          && current.suit() == facts.conditions().leadSuit()
          && facts.cards().outsideCards().contains(Rules.mighty(view.contract().trump()))
          && facts.remainingSeats().stream()
              .anyMatch(seat -> facts.teams().friendSeat().map(seat::equals).orElse(true))) {
        var ownTrump = new TrumpControl(view, facts).own();
        boolean trumpLead = view.contract().trump().matches(current.suit());
        boolean survives =
            trumpLead
                && ownTrump.stream()
                    .max(Comparator.comparingInt(card -> card.rank().value()))
                    .filter(card -> new TrumpSurvival(view, facts).survives(card))
                    .isPresent();
        var pressure =
            PlaySupport.ordinary(facts.winningActions(), view).stream()
                .filter(legal::contains)
                .filter(action -> ((StandardCard) action.card()).suit() == current.suit())
                .filter(action -> action.card().points() > 0 || facts.isSuitTop(action.card()))
                .filter(action -> !trumpLead || !survives && !facts.isSuitTop(action.card()))
                .min(
                    Comparator.comparingInt(
                        action -> ((StandardCard) action.card()).rank().value()));
        if (pressure.isPresent()) {
          return Optional.of(
              new PlayDecision(pressure.get(), "주공의 현재 카드를 최소 상위로 압박해 뒤 마이티 프렌드의 지원을 요구합니다."));
        }
      }
      int points = facts.trickPoints();
      var joker =
          facts.winningActions().stream().filter(a -> a.card() instanceof Joker).findFirst();
      if (joker.isPresent()
          && !mightyCanOvertake
          && points >= 2
          && new TrumpControl(view, facts).own().size() >= 3
          && !view.contract().trump().matches(facts.conditions().leadSuit())) {
        return Optional.of(
            new PlayDecision(joker.get(), "조커로 주공의 선과 점수를 빼앗고 여러 장의 기루를 이후 간 공격에 남깁니다."));
      }
    }
    var jokerPressure = OppositionJokerPressure.choose(view, facts, legal);
    if (jokerPressure.isPresent()) {
      return jokerPressure;
    }
    if (!facts.allyWinning() && view.contract().trump().matches(facts.conditions().leadSuit())) {
      var own = new TrumpControl(view, facts).own();
      var joker =
          facts.winningActions().stream().filter(a -> a.card() instanceof Joker).findFirst();
      if (joker.isPresent()
          && !mightyCanOvertake
          && own.size() >= 2
          && winner.action().card().points() > 0
          && PlaySupport.ordinary(facts.winningActions(), view).isEmpty()) {
        return Optional.of(
            new PlayDecision(joker.get(), "조커로 점수 기루를 잡고 자기 기루의 장수와 후속 공격 선택권을 남깁니다."));
      }
    }
    return Optional.empty();
  }
}
