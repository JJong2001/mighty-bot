package mighty.ai.play.friend;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.ai.play.*;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.friend.CardFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.Joker;
import mighty.model.Rank;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** 프렌드 후수 우선순위: 초구 신호 → 주력 순회 → 호출 → 점수 지원 → 동료 보호 → 승리 확보. */
final class FriendFollowStrategy {

  static PlayDecision choose(View view, PlayFacts facts, List<Action> legal) {
    var jokerResponse = answerJokerRequest(view, facts, legal);
    if (jokerResponse.isPresent()) return jokerResponse.get();
    var preserved = NoTrumpReturn.preservePromotedTop(view, facts, legal);
    if (preserved.isPresent()) {
      return preserved.get();
    }
    var fullResponse = takeFullNoTrumpCall(view, facts, legal);
    if (fullResponse.isPresent()) {
      return fullResponse.get();
    }
    if (view.contract().trump() == Trump.NO_TRUMP
        && view.trickNumber().value() == 2
        && view.trick().get(0).seat().equals(view.context().declarer())
        && facts.conditions().jokerCalled()
        && view.publicCardHistory().wasPlayedBy(view.self(), Joker.INSTANCE)
        && view.friendSelection() instanceof CardFriend friend
        && friend.card() instanceof StandardCard target
        && target.suit() == Suit.CLUB) {
      var response = facts.winningActions().stream()
          .filter(legal::contains)
          .filter(action -> action.card().equals(target))
          .findFirst();
      if (response.isPresent()) {
        return new PlayDecision(response.get(), "초구에 조커를 버렸으므로 2구 콜에 지정 클로버로 응답합니다.");
      }
    }
    var discardedGun = JokerCallPlan.discardFriendlyGun(view, facts, legal);
    if (discardedGun.isPresent()) return discardedGun.get();
    var promoted = FriendWinningSupport.promotedRun(view, facts, legal);
    if (promoted.isPresent()) {
      return promoted.get();
    }
    var ordinaryWin = FriendWinningSupport.confirmedOrdinary(view, facts, legal);
    if (ordinaryWin.isPresent()) {
      return ordinaryWin.get();
    }
    var trumpResponse = FriendTrumpResponse.choose(view, facts, legal);
    if (trumpResponse.isPresent()) {
      return trumpResponse.get();
    }
    if (view.contract().trump() == Trump.NO_TRUMP
        && view.contract().points() >= 16
        && view.context().friendStatus() instanceof UnrevealedFriend
        && view.trick().get(0).seat().equals(view.context().declarer())
        && view.trick().get(0).action().card() instanceof StandardCard lead
        && lead.points() == 0
        && view.friendSelection() instanceof CardFriend friend
        && friend.card() instanceof StandardCard called
        && called.suit() == lead.suit()
        && !called.equals(Rules.mighty(Trump.NO_TRUMP))) {
      var response =
          facts.winningActions().stream()
              .filter(legal::contains)
              .filter(action -> action.card().equals(called))
              .findFirst();
      if (response.isPresent()) {
        return new PlayDecision(response.get(), "주공이 지정 문양의 물패로 찾으면 지정 카드로 선을 받습니다.");
      }
    }
    var openingSignal = respectOpeningSignal(view, facts, legal);
    if (openingSignal.isPresent()) {
      return openingSignal.get();
    }
    var waiting = FriendRiskSupport.beforeDeclarerResponse(view, facts, legal);
    if (waiting.isPresent()) {
      return waiting.get();
    }
    var requested = FriendSupportIntent.requestedSpecial(view, facts).filter(legal::contains);
    if (requested.isPresent()) {
      return new PlayDecision(requested.get(), "주공이 요청한 특수카드로 응답하고 일반 카드는 반환과 후속 승리에 남깁니다.");
    }
    var aceRun = FriendAceRun.answer(view, facts, legal);
    if (aceRun.isPresent()) {
      return aceRun.get();
    }
    var continuingRun = supportContinuingRun(view, facts, legal);
    if (continuingRun.isPresent()) {
      return continuingRun.get();
    }
    var probe = FriendTrumpProbe.choose(view, facts, legal);
    if (probe.isPresent()) {
      return probe.get();
    }
    var lowTrump = FriendRiskSupport.onLowTrumpProbe(view, facts, legal);
    if (lowTrump.isPresent()) {
      return lowTrump.get();
    }
    var points = FriendPointSupport.choose(view, facts, legal);
    if (points.isPresent()) {
      return points.get();
    }
    var protectedAlly = FollowStrategy.protectAlly(view, facts, legal);
    if (protectedAlly.isPresent()) {
      return protectedAlly.get();
    }
    var jokerReserve = FriendRiskSupport.reserveJokerForHigherTrump(view, facts, legal);
    if (jokerReserve.isPresent()) {
      return jokerReserve.get();
    }
    var winningSupport = FriendWinningSupport.choose(view, facts, legal);
    if (winningSupport.isPresent()) {
      return winningSupport.get();
    }
    var ruff = RuffPlan.choose(view, facts, legal);
    if (ruff.isPresent()) {
      return new PlayDecision(ruff.get(), "프렌드도 상위 소모를 버틸 장수를 보고 점수 간과 낮은 간을 구분합니다.");
    }
    var securedSupport = secureWinningSupport(view, facts, legal);
    if (securedSupport.isPresent()) {
      return securedSupport.get();
    }
    var passing = FriendRiskSupport.choose(view, facts, legal);
    if (passing.isPresent()) {
      return passing.get();
    }
    return FollowStrategy.choose(view, facts, legal);
  }

  /** 풀노에서는 지정 프렌드를 공개하고 주력 반환에 쓸 선을 확보합니다. */
  private static Optional<PlayDecision> answerJokerRequest(
      View view, PlayFacts facts, List<Action> legal) {
    if (view.contract().trump() != Trump.NO_TRUMP || view.contract().points() < 15
        || view.trickNumber().isFirst() || view.trickNumber().isLast()
        || !(view.context().friendStatus() instanceof UnrevealedFriend)
        || !(view.friendSelection() instanceof CardFriend f && f.card() instanceof Joker)
        || !view.trick().get(0).seat().equals(view.context().declarer())
        || !(view.trick().get(0).action() instanceof StandardPlay lead)
        || lead.call() || lead.card().points() != 0 || facts.isSuitTop(lead.card())
        || FriendSupportIntent.primaryRunContinuing(view, facts)) return Optional.empty();
    var joker = facts.winningActions().stream().filter(legal::contains)
        .filter(a -> a.card() instanceof Joker).findFirst();
    if (joker.isEmpty()) return Optional.empty();
    if (view.contract().points() == mighty.game.bidding.Bid.MAX_POINTS)
      return Optional.of(new PlayDecision(joker.get(), "풀노는 호출 구에 조커로 응답해 주공의 승구 계획을 잇습니다."));
    var target = NoTrumpExtraSupport.jokerReturn(view, lead.card().suit(), view.context().history().size());
    var ordinary = PlaySupport.ordinary(facts.winningActions(), view).stream()
        .filter(legal::contains)
        .filter(a -> facts.isSecured(new PublicPlay(view.self(), a)))
        .toList();
    var preserving = ordinary.stream()
        .filter(a -> view.hand().stream().anyMatch(c -> c instanceof StandardCard card
            && card.suit() == target && !card.equals(a.card())
            && !card.equals(Rules.mighty(Trump.NO_TRUMP))))
        .min(Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()))
        .map(a -> new PlayDecision(a, "일반 카드로 호출 구를 확보하고 요청 문양을 반환한 뒤 조커로 한 번 더 돕습니다."));
    if (preserving.isEmpty() && !ordinary.isEmpty() && target == lead.card().suit())
      return Optional.of(new PlayDecision(joker.get(), "요청 문양의 마지막 한 장을 반환하려고 조커로 받습니다."));
    return preserving;
  }

  private static Optional<PlayDecision> takeFullNoTrumpCall(
      View view, PlayFacts facts, List<Action> legal) {
    var called = NoTrumpReturn.fullDesignatedCard(view);
    var lead = view.trick().get(0);
    if (called.isEmpty()
        || !lead.seat().equals(view.context().declarer())
        || !(lead.action() instanceof StandardPlay opening)
        || facts.currentWinner().filter(lead::equals).isEmpty()) {
      return Optional.empty();
    }
    boolean unrevealed = view.context().friendStatus() instanceof UnrevealedFriend;
    if (unrevealed && called.get().suit() != facts.conditions().leadSuit()) {
      return Optional.empty();
    }
    boolean mightyHandoff = NoTrumpReturn.fullMightyHandoff(view, facts, opening.card()).isPresent();
    if (!unrevealed && !mightyHandoff) {
      return Optional.empty();
    }
    return facts.winningActions().stream()
        .filter(legal::contains)
        .filter(action -> unrevealed
            ? action.card().equals(called.get())
            : action.card() instanceof StandardCard card && card.suit() == opening.card().suit())
        .filter(action -> facts.isSecured(new PublicPlay(view.self(), action))
            || unrevealed && fullOpeningHonorSignal(view, facts, opening.card(), called.get())
            || mightyHandoff && noEnemyOvertakeExceptMighty(view, facts, action))
        .min(Comparator.comparingInt(action -> ((StandardCard) action.card()).rank().value()))
        .map(action -> new PlayDecision(
            action, unrevealed
                ? "풀노의 지정 카드로 호출 구를 확보하고 주력 문양을 반환합니다."
                : "주공이 사이드로 넘기는 선을 받고, 마이티로 받을 주력 문양을 반환합니다.", true));
  }

  private static boolean noEnemyOvertakeExceptMighty(View view, PlayFacts facts, Action action) {
    int strength = Rules.strength(action.card(), facts.conditions());
    var mighty = Rules.mighty(view.contract().trump());
    return facts.cards().outsideCards().stream()
        .filter(card -> !card.equals(mighty) && Rules.strength(card, facts.conditions()) > strength)
        .noneMatch(card -> facts.locations().possibleHolders(card).stream()
            .anyMatch(facts.remainingSeats()::contains));
  }

  /** 풀노 지정 상위의 바로 아래 숫자로 시작하면, 더 높은 스페이드는 주공 쪽 신호로 읽습니다. */
  private static boolean fullOpeningHonorSignal(
      View view, PlayFacts facts, StandardCard opening, StandardCard called) {
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (!view.trickNumber().isFirst()
        || called.suit() != mighty.suit()
        || called.rank().value() < Rank.QUEEN.value()
        || called.rank().value() != opening.rank().value() + 1) {
      return false;
    }
    // 자기 패·공개 기록과 맞지 않는 상위 보유 추정은 채택하지 않습니다.
    return facts.cards().outsideCards(called.suit()).stream()
        .filter(card -> card.rank().value() > called.rank().value())
        .map(facts.locations()::possibleHolders)
        .filter(holders -> facts.remainingSeats().stream().anyMatch(holders::contains))
        .allMatch(holders -> holders.contains(view.context().declarer()));
  }

  /** 조커프 주공의 사이드 초구 신호에 응답합니다. */
  private static Optional<PlayDecision> respectOpeningSignal(
      View view, PlayFacts facts, List<Action> legal) {
    if (view.contract().trump() != Trump.NO_TRUMP
        && DeclarerOpeningSignal.sidePointLead(view).isPresent()) {
      var passing =
          legal.stream()
              .filter(
                  action ->
                      action.card() instanceof StandardCard card
                          && !view.contract().trump().matches(card.suit())
                          && !card.equals(Rules.mighty(view.contract().trump()))
                          && !facts.winningActions().contains(action))
              .toList();
      if (!passing.isEmpty()) {
        return Optional.of(
            new PlayDecision(
                PlaySupport.cheapest(passing, view), "조커프 주공의 사이드 초구에 간으로 선을 빼앗지 않습니다."));
      }
    }
    return Optional.empty();
  }

  /** 이미 공개된 주력 순회를 새 호출로 오인하지 않고 점수 지원과 조커 보존을 판단합니다. */
  static Optional<PlayDecision> unblockDeclarer(
      View view, PlayFacts facts, List<Action> legal) {
    var history = view.context().history();
    var declarer = view.context().declarer();
    if (history.isEmpty() || view.contract().trump() != Trump.NO_TRUMP
        || !view.trick().get(0).seat().equals(declarer)
        || !(view.trick().get(0).action() instanceof StandardPlay lead)
        || lead.call() || lead.card().equals(Rules.mighty(Trump.NO_TRUMP))
        || !facts.currentWinner().orElseThrow().seat().equals(declarer)
        || !facts.isSuitTop(lead.card())) return Optional.empty();
    var previous = history.get(history.size() - 1);
    if (!previous.winner().equals(declarer) || previous.cards().stream().noneMatch(p ->
        p.seat().equals(declarer) && p.action().card() instanceof StandardCard c
            && c.suit() == lead.card().suit() && c.rank().value() > lead.card().rank().value()
            && !c.equals(Rules.mighty(Trump.NO_TRUMP)))) return Optional.empty();
    // 주공이 다른 문양에 버린 패는 짧은 잔여 탑 정리일 수도 있다.
    // 이때는 강제 소모하지 않고 기존 선 회수·점수 지원 판단에 맡긴다.
    if (history.stream().anyMatch(trick ->
        Rules.conditionsFor(Trump.NO_TRUMP, trick.number(), trick.cards().get(0).action())
            .leadSuit() != lead.card().suit()
            && trick.cards().stream().anyMatch(p -> p.seat().equals(declarer)
                && p.action().card() instanceof StandardCard c && c.suit() == lead.card().suit()
                && !c.equals(Rules.mighty(Trump.NO_TRUMP))))) return Optional.empty();
    var following = PlaySupport.ordinary(legal, view).stream()
        .filter(a -> ((StandardCard) a.card()).suit() == lead.card().suit()).toList();
    if (following.size() < 2) return Optional.empty();
    // 물패를 한 장 더 내도 다음 순회에 선을 양보할 수 있으면 탑을 서둘러 버리지 않는다.
    if (following.stream().filter(a -> a.card().points() == 0).count() > 1
        && !FriendSupportIntent.primaryRunContinuing(view, facts)) return Optional.empty();
    var high = PlaySupport.highest(following);
    if (high.card().points() == 0 || !facts.isSuitTop(high.card())
        || ((StandardCard) high.card()).rank().value() >= lead.card().rank().value())
      return Optional.empty();
    return Optional.of(new PlayDecision(high, "주공의 연속 승리를 막을 상위를 먼저 처리합니다.", true));
  }

  private static Optional<PlayDecision> supportContinuingRun(
      View view, PlayFacts facts, List<Action> legal) {
    if (FriendSupportIntent.primaryRunContinuing(view, facts)) {
      var passing = facts.passingActions(PlaySupport.ordinary(legal, view));
      FriendResources resources = new FriendResources(view, facts);
      var points =
          passing.stream()
              .filter(a -> a.card().points() > 0)
              .filter(a -> !resources.preserve((StandardCard) a.card()))
              .min(Comparator.comparingInt(a -> resources.supportCost((StandardCard) a.card())));
      if (points.isPresent()) {
        return Optional.of(
            new PlayDecision(points.get(), "공개된 주력 순회에 점수를 미리 지원해 마지막 구의 강제 점수 제출을 막습니다."));
      }
      if (!passing.isEmpty()) {
        return Optional.of(
            new PlayDecision(
                passing.stream()
                    .min(
                        Comparator.comparingInt(
                            a -> resources.discardCost((StandardCard) a.card())))
                    .orElseThrow(),
                "공개된 주력 승리 순회를 새 호출로 오해하지 않고 조커를 사이드 요청에 남깁니다."));
      }
    }
    return Optional.empty();
  }

  /** 앞선 호출·동료 보호가 해당하지 않을 때 일반 승리, 마이티, 조커 순으로 확인합니다. */
  private static Optional<PlayDecision> secureWinningSupport(
      View view, PlayFacts facts, List<Action> legal) {
    if (view.trick().size() == 4 && !facts.allyWinning()) {
      var winners = PlaySupport.ordinary(facts.winningActions(), view);
      if (!winners.isEmpty()) {
        return Optional.of(
            new PlayDecision(
                PlaySupport.cheapest(winners, view), "마지막 자리에서 실제 승리를 확인하고 가장 작은 일반 카드로 이깁니다."));
      }
    }
    if (!facts.allyWinning()) {
      var tops =
          PlaySupport.ordinary(facts.winningActions(), view).stream()
              .filter(a -> facts.isSuitTop(a.card()))
              .toList();
      if (!tops.isEmpty()) {
        return Optional.of(
            new PlayDecision(
                PlaySupport.cheapest(tops, view), "주공의 앞뒤 위치와 관계없이 실제 야당 선두를 일반 탑카로 잡아 지원합니다."));
      }
      var mightyAction =
          legal.stream()
              .filter(a -> a.card().equals(Rules.mighty(view.contract().trump())))
              .findFirst();
      List<Action> ordinaryWinners = PlaySupport.ordinary(facts.winningActions(), view);
      boolean ordinaryTop =
          ordinaryWinners.stream()
              .anyMatch(
                  a ->
                      facts.isSuitTop(a.card()) || facts.isSecured(new PublicPlay(view.self(), a)));
      if (mightyAction.isPresent() && !ordinaryTop) {
        return Optional.of(
            new PlayDecision(mightyAction.get(), "실제 야당 선두를 불확실한 Q로 덮지 않고 마이티로 잡아 주공에게 연결합니다."));
      }
    }
    if (!view.contract().trump().matches(facts.conditions().leadSuit())) {
      List<Action> tops =
          PlaySupport.ordinary(facts.winningActions(), view).stream()
              .filter(a -> ((StandardCard) a.card()).suit() == facts.conditions().leadSuit())
              .filter(a -> facts.isSuitTop(a.card()))
              .toList();
      if (!tops.isEmpty()) {
        return Optional.of(
            new PlayDecision(
                PlaySupport.cheapest(tops, view),
                "주공이 이미 확보한 승리가 아니므로 돌아온 문양을 일반 탑카로 잡아 반환 기회를 만듭니다."));
      }
    }
    if (!facts.allyWinning()) {
      var joker =
          facts.winningActions().stream().filter(a -> a.card() instanceof Joker).findFirst();
      if (joker.isPresent()) {
        return Optional.of(
            new PlayDecision(joker.get(), "불확실한 일반 역전 대신 조커로 야당 선두를 잡고 주공에게 반환합니다."));
      }
    }
    return Optional.empty();
  }
}
