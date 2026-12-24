package mighty.ai.play.opposition;

import java.util.*;
import mighty.ai.play.*;
import mighty.game.action.Action;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.*;

/** 주공의 운영을 막는 수비를 남기고, 다른 문양의 점수는 현재 공격 기회에 처리합니다. */
final class OppositionSupport {

  private OppositionSupport() {}

  /** 마이티가 소모된 뒤 야당 조커가 구를 확보하면 짧은 점수 기루를 처리합니다. */
  static Optional<PlayDecision> feedSecuredJoker(View view, PlayFacts facts, List<Action> legal) {
    var winner = facts.currentWinner().orElseThrow();
    if (!(winner.action().card() instanceof Joker)
        || !facts.allyWinning()
        || !view.publicCardHistory().cards().contains(Rules.mighty(view.contract().trump()))) {
      return Optional.empty();
    }
    var resources = facts.resources();
    return PlaySupport.ordinary(legal, view).stream()
        .filter(action -> action.card().points() > 0)
        .min(resources.supportOrder())
        .map(action -> new PlayDecision(action, "확보된 야당 조커 승리에 지원하되 행동 후 탑과 받침 손실이 작은 점수를 고릅니다."));
  }

  /** 낮은 선출에 대응하되, 다음 구에 쓸 독립 승구와 현재 처리할 점수를 분리합니다. */
  static Optional<PlayDecision> feedOnDeclarerYield(View view, PlayFacts facts, List<Action> legal) {
    var declarer = view.context().declarer();
    var lead = view.trick().get(0);
    if (!lead.seat().equals(declarer) || !(lead.action().card() instanceof StandardCard card)
        || card.points() != 0 || card.equals(Rules.mighty(view.contract().trump())))
      return Optional.empty();

    var points = PlaySupport.ordinary(legal, view).stream()
        .filter(a -> a.card().points() > 0).toList();
    if (points.isEmpty()) return Optional.empty();

    var current = facts.currentWinner().orElseThrow();
    boolean secured = facts.isAllyTrickSecured();
    var behind = new TrickContinuation(view, facts);
    var follow = secured ? Optional.<TrickContinuation.FollowOpportunity>empty()
        : behind.alliedFollowBehind().filter(r -> (r.onlyAlliedCandidates()
            || r.alliedEvidenceDominates())
            && facts.locations().mayPlay(r.seat(), r.card(), facts.conditions()));
    var ruff = secured ? Optional.<TrickContinuation.RuffOpportunity>empty()
        : behind.alliedRuffBehind().filter(r -> r.knownVoid()
            && (r.ownershipWeight() > 1 - r.ownershipWeight()
                || facts.locations().possibleHolders(r.card()).stream().allMatch(
                    seat -> facts.teams().isAlly(seat) && facts.remainingSeats().contains(seat))));
    if (!secured && follow.isEmpty() && ruff.isEmpty()) return Optional.empty();

    Card projectedWinner = follow.map(r -> (Card) r.card()).orElse(null);
    if (ruff.isPresent() && (projectedWinner == null
        || Rules.strength(ruff.get().card(), facts.conditions())
            > Rules.strength(projectedWinner, facts.conditions()))) {
      projectedWinner = ruff.get().card();
    }
    int projected = projectedWinner == null ? 0 : projectedWinner.points();
    // 뒤에서 낼 카드가 공개 제약상 모두 점수일 때만 추가 한 장으로 셉니다.
    var rearWinner = projectedWinner;
    var winningSeat = projectedWinner == null ? current.seat()
        : ruff.isPresent() && ruff.get().card().equals(projectedWinner)
            ? ruff.get().seat() : follow.orElseThrow().seat();
    for (var seat : facts.remainingSeats()) {
      if (!facts.teams().isAlly(seat) || seat.equals(winningSeat)) continue;
      var possible = facts.cards().outsideCards().stream()
          .filter(c -> facts.locations().mayPlay(seat, c, facts.conditions())).toList();
      if (!possible.isEmpty() && possible.stream().allMatch(c -> c.points() > 0)) projected++;
    }
    int needed = ContractFailurePressure.pointsToDefeat(view, facts);
    boolean closes = facts.trickPoints() + projected < needed
        && facts.trickPoints() + projected + 1 >= needed;
    int remainingPointCards = (int) view.hand().stream().filter(c -> c.points() > 0).count();
    var resources = facts.resources();
    // 확정 탑을 한 장씩 내고 이번 구를 빼면, 나머지 미래 구에서 점수를 처리해야 합니다.
    long ownWinningTurns = remainingPointCards < 2 ? 0 : view.hand().stream()
        .filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
        .filter(c -> facts.isMasterLead(new mighty.game.action.StandardPlay(c, false)))
        .count();
    boolean congested = remainingPointCards - ownWinningTurns > 1
        && (remainingPointCards >= view.hand().size() - 1
            || (needed > 0 && remainingPointCards >= needed));
    // 실패 후에는 다른 점수가 남아 있으면 짧은 부기루를 정리할 수 있다.
    // 기루 차단, 확정 승구와 주공의 마지막 점수 패를 막는 카드는 계속 보존한다.
    boolean collect = needed <= 0 && remainingPointCards > 1;
    return points.stream()
        .filter(a -> !facts.winningActions().contains(a)
            || (rearWinner != null && Rules.strength(a.card(), facts.conditions())
                < Rules.strength(rearWinner, facts.conditions())))
        .filter(a -> closes || (resources.controlLoss(a) == 0 && !facts.isSuitTop(a.card()))
            || (collect && expendableSidePoint(view, facts, behind, a))
            || (secured && congested
                && !view.contract().trump().matches(((StandardCard) a.card()).suit())
                && !facts.isMasterLead(a)
                && !resources.after(null, ((StandardCard) a.card()).suit()).survivesWorst()))
        .min(Comparator.comparing(resources::exposure)
            .thenComparingInt(a -> sideLength(view, (StandardCard) a.card()))
            .thenComparing(resources.supportOrder()))
        .map(a -> new PlayDecision(a, closes
            ? "뒤 야당이 구를 잡는 카드의 점수까지 합쳐 공약 실패선을 확보합니다."
            : collect
                ? "공약 실패 후 추가 득점을 위해 후속 수비를 남기고 점수를 싣습니다."
            : "주공의 낮은 선출을 야당이 받을 때 다음 승구와 받침을 남기고 처리할 점수를 싣습니다.",
            true));
  }

  private static boolean expendableSidePoint(
      View view, PlayFacts facts, TrickContinuation continuation, Action action) {
    var card = (StandardCard) action.card();
    return !view.contract().trump().matches(card.suit())
        && !facts.isMasterLead(action)
        && !continuation.spendsLastPointGuard(card);
  }

  private static int sideLength(View view, StandardCard card) {
    if (view.contract().trump().matches(card.suit())) return Integer.MAX_VALUE;
    return (int) view.hand().stream()
        .filter(c -> c instanceof StandardCard held && held.suit() == card.suit()
            && !held.equals(Rules.mighty(view.contract().trump())))
        .count();
  }

  /** 주공이 지나친 공개 미출 상위에 대해 뒤 야당의 보유 근거가 충분한지 봅니다. */
  static Optional<PlayDecision> feedInferredTrumpControl(
      View view, PlayFacts facts, List<Action> legal) {
    var declarer = view.context().declarer();
    var lead = view.trick().get(0);
    var suit = facts.conditions().leadSuit();
    if (!lead.seat().equals(declarer)
        || !view.contract().trump().matches(suit)
        || !(lead.action().card() instanceof StandardCard opening)
        || opening.suit() != suit) {
      return Optional.empty();
    }
    var winner = facts.currentWinner().orElseThrow();
    var controls = new ArrayList<>(facts.cards().outsideCards(suit));
    if (winner.action().card() instanceof StandardCard current && current.suit() == suit) {
      controls.add(current);
    }
    // 마지막 지원 기회에는 지금 실을 점수와 뒤 야당이 더할 수 있는 점수를 함께 본다.
    if (facts.cards().trumps().own().isEmpty() && !facts.allyWinning()) {
      var opportunity = new TrickContinuation(view, facts).alliedTrumpFollowBehind();
      if (opportunity.isPresent()) {
        var top = opportunity.get().card();
        var ruffer = facts.cards().trumps().supportedRuffer(top, facts);
        int needed = ContractFailurePressure.pointsToDefeat(view, facts) - facts.trickPoints();
        long allies = facts.remainingSeats().stream().filter(facts.teams()::isAlly).count();
        if (ruffer.isPresent() && needed > top.points()) {
          var points = PlaySupport.ordinary(legal, view).stream()
              .filter(a -> a.card().points() > 0)
              .filter(a -> needed <= allies + 1 || view.hand().stream()
                  .anyMatch(other -> other instanceof StandardCard high
                      && a.card() instanceof StandardCard point && high.suit() == point.suit()
                      && high.rank().value() > point.rank().value()
                      && facts.cards().outsideCards(high.suit()).stream()
                          .noneMatch(c -> c.rank().value() > high.rank().value())))
              .min(Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()));
          if (points.isPresent()) {
            return Optional.of(new PlayDecision(points.get(),
                "주공의 조커 사용과 뒤 야당의 연결 기루 간을 근거로 공약 실패에 필요한 점수를 지원합니다.", true));
          }
        }
      }
    }
    var inferred = controls.stream()
        .filter(c -> facts.behavior().declarerPassedTrumpHonor(c)
            || c.rank() == Rank.ACE && facts.behavior().trumpAceBypassedAgainstKing())
        .filter(c -> !facts.cards().isDesignatedFriendCard(c))
        .max(Comparator.comparingInt(c -> c.rank().value()));
    if (inferred.isEmpty()) return Optional.empty();
    var control = inferred.get();
    if (winner.action().card().equals(control)) {
      if (!facts.allyWinning() || !facts.isSecured(winner)) return Optional.empty();
    } else {
      int strength = Rules.strength(control, facts.conditions());
      if (strength <= Rules.strength(winner.action().card(), facts.conditions())
          || facts.cards().outsideCards().stream()
              .filter(card -> Rules.strength(card, facts.conditions()) > strength)
              .anyMatch(
                  card ->
                      facts.locations().possibleHolders(card).stream()
                          .anyMatch(facts.remainingSeats()::contains))) {
        return Optional.empty();
      }
      var holders = facts.locations().possibleHolders(control);
      // 주공에게 없다는 신호만으로 뒤 야당 보유를 확정하지 않습니다.
      var supported = holders.stream()
          .filter(seat -> facts.locations().supportedHolder(seat, control)).toList();
      if (supported.isEmpty()
          || !supported.stream()
              .allMatch(
                  seat -> facts.remainingSeats().contains(seat) && facts.teams().isAlly(seat))) {
        return Optional.empty();
      }
    }
    return PlaySupport.ordinary(legal, view).stream()
        .filter(action -> action.card().points() > 0 && !action.card().equals(control))
        .filter(action -> Rules.strength(action.card(), facts.conditions())
            < Rules.strength(control, facts.conditions()))
        .min(facts.resources().supportOrder())
        .map(action -> new PlayDecision(action,
            "주공이 지나친 미출 상위의 공개 위치 추정으로 뒤 야당 승구에 점수를 싣습니다.",
            true));
  }

  static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> legal) {
    var follow = new TrickContinuation(view, facts).alliedFollowBehind();
    boolean backedFollow =
        follow
            .filter(
                r ->
                    r.onlyAlliedCandidates()
                        || r.alliedEvidenceDominates()
                            && view.hand().stream().filter(c -> c.points() > 0).count() >= 2)
            .isPresent();
    boolean teamCanTake = oppositionBehindCanTake(view, facts) || backedFollow;
    var ruff = new TrickContinuation(view, facts).alliedRuffBehind();
    // 유일한 점수는 불확실한 간에 걸지 않습니다. 무문양과 기루 위치가 함께 강할 때는 예외입니다.
    boolean ruffSupport =
        ruff.filter(
                r ->
                    view.hand().stream().filter(c -> c.points() > 0).count() >= 2
                        || r.knownVoid() && r.ownershipWeight() >= 0.75)
            .isPresent();
    if (!teamCanTake && !supportOpportunity(view, facts) && !ruffSupport) {
      return Optional.empty();
    }
    DeclarerPressure pressure = new DeclarerPressure(view, facts);
    int strength =
        Rules.strength(facts.currentWinner().orElseThrow().action().card(), facts.conditions());
    var feed =
        PlaySupport.ordinary(legal, view).stream()
            .filter(a -> a.card().points() > 0)
            .filter(a -> !view.contract().trump().matches(((StandardCard) a.card()).suit()))
            .filter(
                a ->
                    Rules.strength(a.card(), facts.conditions()) <= strength
                        || (facts.allyWinning()
                            && !view.contract().trump().matches(facts.conditions().leadSuit())
                            && (shortPoints(view)
                                || view.hand().stream().filter(c -> c.points() > 0).count() >= 4)))
            .filter(a -> !pressure.defense((StandardCard) a.card()))
            .min(
                Comparator.<Action>comparingInt(
                        a ->
                            facts
                                    .cards()
                                    .isVoid(
                                        view.context().declarer(), ((StandardCard) a.card()).suit())
                                ? 0
                                : 1)
                    .thenComparingInt(a -> supportCost((StandardCard) a.card())));
    return feed.map(
        action ->
            preserveSideGuard(view, facts, legal, action)
                .orElseGet(
                    () ->
                        new PlayDecision(
                            action, "주공 부기루를 직접 막을 수비를 남기고 다른 문양의 점수를 공격 기회에 지원합니다.")));
  }

  private static Optional<PlayDecision> preserveSideGuard(
      View view, PlayFacts facts, List<Action> legal, Action feed) {
    if (!facts.remainingSeats().isEmpty()
        || !facts.allyWinning()
        || ((StandardCard) feed.card()).suit() == facts.conditions().leadSuit()) {
      return Optional.empty();
    }
    var water =
        facts.passingActions(PlaySupport.ordinary(legal, view)).stream()
            .filter(action -> action.card().points() == 0)
            .toList();
    if (water.isEmpty()) {
      return Optional.empty();
    }
    var alternative = PlaySupport.cheapest(water, view);
    var retained = facts.board().planAfter(view, alternative);
    if (!retained.sideGuards().contains(feed.card())
        || retained.leadProspect() != BoardInference.LeadProspect.OWN_SIDE) {
      return Optional.empty();
    }
    var invested = facts.board().planAfter(view, feed);
    if (invested.leadProspect() != retained.leadProspect()
        || (invested.pointsNeededToSet().orElseThrow() == 0
            && retained.pointsNeededToSet().orElseThrow() > 0)) {
      return Optional.empty();
    }
    return Optional.of(
        new PlayDecision(alternative, "이번 점수로 공약 성패가 확정되지 않아 주공이 다시 돌릴 수 있는 부기루 수비를 남깁니다.", true));
  }

  static Optional<PlayDecision> investInsteadOfCheapOvertake(
      View view, PlayFacts facts, List<Action> winners, Action cheapest) {
    if (cheapest.card().points() != 0
        || !(cheapest.card() instanceof StandardCard low)
        || low.suit() != facts.conditions().leadSuit()
        || !view.trick().get(0).seat().equals(view.context().declarer())) {
      return Optional.empty();
    }
    var points =
        winners.stream()
            .filter(
                action ->
                    action.card() instanceof StandardCard card
                        && card.suit() == low.suit()
                        && card.points() > 0)
            .toList();
    if (points.isEmpty()) {
      return Optional.empty();
    }
    var retained = facts.board().planAfter(view, cheapest);
    if (retained.leadProspect() != BoardInference.LeadProspect.OWN_SIDE) {
      return Optional.empty();
    }
    return points.stream()
        .filter(action -> retained.unsupportedPromotions().contains(action.card()))
        .filter(action -> !retained.sideGuards().contains(action.card()))
        .filter(
            action -> {
              var invested = facts.board().planAfter(view, action);
              return invested.leadProspect() == retained.leadProspect()
                  && invested.pointsNeededToSet().orElseThrow()
                      <= retained.pointsNeededToSet().orElseThrow();
            })
        .min(Comparator.comparingInt(action -> supportCost((StandardCard) action.card())))
        .map(
            action ->
                new PlayDecision(action, "같이 선을 확보할 수 있으면 외부 상위와 받침을 비교해 승격이 어려운 점수를 확보합니다."));
  }

  private static boolean oppositionBehindCanTake(View view, PlayFacts facts) {
    var friend = facts.teams().friendSeat();
    if (friend.isEmpty()
        || facts.remainingSeats().isEmpty()
        || !facts.remainingSeats().stream().allMatch(facts.teams()::isAlly)) {
      return false;
    }
    var winner = facts.currentWinner().orElseThrow();
    if (facts.allyWinning()) {
      return true;
    }
    if (winner.action().card().points() != 0
        || !(winner.action().card() instanceof StandardCard card)) {
      return false;
    }
    int strength = Rules.strength(card, facts.conditions());
    return facts.cards().outsideCards().stream()
        .filter(StandardCard.class::isInstance)
        .map(StandardCard.class::cast)
        .filter(
            higher ->
                higher.suit() == facts.conditions().leadSuit()
                    && !higher.equals(Rules.mighty(view.contract().trump())))
        .anyMatch(
            higher ->
                Rules.strength(higher, facts.conditions()) > strength
                    && facts.remainingSeats().stream()
                        .anyMatch(seat -> !facts.cards().isVoid(seat, higher.suit())));
  }

  private static boolean shortPoints(View view) {
    return java.util.Arrays.stream(Suit.values())
        .filter(s -> !view.contract().trump().matches(s))
        .anyMatch(
            s -> {
              var cards =
                  view.hand().stream()
                      .filter(c -> c instanceof StandardCard card && card.suit() == s)
                      .toList();
              return cards.size() >= 2
                  && cards.size() <= 3
                  && cards.stream().anyMatch(c -> c.points() > 0);
            });
  }

  private static int supportCost(StandardCard card) {
    // 다른 지원 점수가 있으면 A를 남기되, 부기루 수비보다 A를 무조건 우선하지 않습니다.
    return card.rank().value();
  }

  private static boolean supportOpportunity(View view, PlayFacts facts) {
    var winner = facts.currentWinner().orElseThrow();
    // 주공이 이미 지는 카드를 낸 기회는 길이나 보유 점수 개수로 막지 않습니다.
    // 뒤 프렌드가 역전할 수 있다는 것만으로 지원을 포기하지 않되, 위의 defense 필터는 유지합니다.
    if (facts.allyWinning()
        && view.trick().stream().anyMatch(p -> p.seat().equals(view.context().declarer()))) {
      return true;
    }
    if (facts.allyWinning()
        && winner.action().card() instanceof StandardCard ruff
        && view.contract().trump().matches(ruff.suit())
        && ruff.suit() != facts.conditions().leadSuit()) {
      return true;
    }
    if (facts.allyWinning()
        && (facts.isSecured(winner)
            || facts.isSuitTop(winner.action().card())
            || winner.action().card().equals(Rules.mighty(view.contract().trump())))) {
      return true;
    }
    boolean declarerOut = facts.discardedOffSuit(view.context().declarer());
    if (declarerOut
        && !winner.seat().equals(view.context().declarer())
        && !facts.teams().friendSeat().filter(winner.seat()::equals).isPresent()) {
      return true;
    }
    long pointLoad = view.hand().stream().filter(c -> c.points() > 0).count();
    if (facts.allyWinning()
        && !view.contract().trump().matches(facts.conditions().leadSuit())
        && winner.action().card() instanceof StandardCard
        && (pointLoad >= 4
            || (shortPoints(view) && !solePointExposedToDeclarerRuff(view, facts, pointLoad)))) {
      return true;
    }
    var lead = view.trick().get(0);
    if (!winner.seat().equals(view.context().declarer())
        || !lead.seat().equals(view.context().declarer())
        || !(lead.action().card() instanceof StandardCard card)) {
      return false;
    }
    if (view.contract().trump().matches(card.suit())) {
      return supportsTrumpWinnerBehind(view, facts, card);
    }
    boolean ordinaryAttack =
        facts.cards().outsideCards().stream()
            .filter(
                c ->
                    c instanceof StandardCard higher
                        && higher.suit() == card.suit()
                        && higher.rank().value() > card.rank().value()
                        && !c.equals(Rules.mighty(view.contract().trump()))
                        && !facts.cards().isDesignatedFriendCard(c))
            // 초구 K 등으로 주공의 잔여 A가 시사되면 이를 뒤 야당의 공격 카드로 세지 않습니다.
            .filter(c -> !facts.locations().suggestedHolders(c).contains(view.context().declarer()))
            .anyMatch(
                c ->
                    facts.remainingSeats().stream()
                        .anyMatch(
                            s ->
                                !s.equals(view.context().declarer())
                                    && !facts.teams().friendSeat().filter(s::equals).isPresent()
                                    && facts.locations().supportedHolder(s, c)));
    if (!ordinaryAttack) {
      return false;
    }
    // 특정 A나 K가 아니라 미소모 일반 상위와 뒤의 공격 가능 자리를 함께 확인합니다.
    return facts.remainingSeats().stream()
        .anyMatch(
            s ->
                !s.equals(view.context().declarer())
                    && !facts.teams().friendSeat().filter(s::equals).isPresent()
                    && !facts.cards().isVoid(s, card.suit()));
  }

  /** 짧은 문양이라는 이유만으로 이미 점수가 실린 구에 마지막 점수를 보태지 않습니다. */
  private static boolean solePointExposedToDeclarerRuff(
      View view, PlayFacts facts, long pointLoad) {
    var declarer = view.context().declarer();
    var leadSuit = facts.conditions().leadSuit();
    if (pointLoad != 1
        || facts.trickPoints() <= pointLoad
        || leadSuit == null
        || !facts.remainingSeats().contains(declarer)
        || facts.locations().countRange(declarer, leadSuit).minimum() > 0) {
      return false;
    }
    int strength =
        Rules.strength(facts.currentWinner().orElseThrow().action().card(), facts.conditions());
    return facts.cards().trumps().outside().stream()
        .anyMatch(
            card ->
                Rules.strength(card, facts.conditions()) > strength
                    && facts.locations().possibleHolders(card).contains(declarer));
  }

  /** 주공이 상위 기루를 돌린 뒤 낮춰 내면 뒤 야당의 미소모 탑 기루에 점수를 지원합니다. */
  private static boolean supportsTrumpWinnerBehind(View view, PlayFacts facts, StandardCard lead) {
    if (lead.points() > 0
        || facts.cards().outsideCards().contains(Rules.mighty(view.contract().trump()))
        || (Rules.strength(Joker.INSTANCE, facts.conditions())
                > Rules.strength(lead, facts.conditions())
            && facts.cards().outsideCards().contains(Joker.INSTANCE))) {
      return false;
    }
    var top =
        facts.cards().outsideCards().stream()
            .filter(StandardCard.class::isInstance)
            .map(StandardCard.class::cast)
            .filter(card -> card.suit() == lead.suit() && card.rank().value() > lead.rank().value())
            .max(Comparator.comparingInt(card -> card.rank().value()));
    if (top.isEmpty() || facts.cards().isDesignatedFriendCard(top.get())) {
      return false;
    }
    boolean declarerPreviouslyLedAboveTop =
        view.context().history().stream()
            .filter(trick -> trick.leader().equals(view.context().declarer()))
            .map(trick -> trick.cards().get(0).action().card())
            .anyMatch(
                card ->
                    card instanceof StandardCard prior
                        && prior.suit() == lead.suit()
                        && prior.rank().value() > top.get().rank().value());
    if (!declarerPreviouslyLedAboveTop) {
      return false;
    }
    var candidates =
        facts.remainingSeats().stream()
            .filter(seat -> !facts.cards().isVoid(seat, lead.suit()))
            .toList();
    return !candidates.isEmpty() && candidates.stream().allMatch(facts.teams()::isAlly);
  }
}
