package mighty.ai.play.opposition;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.PlaySupport;
import mighty.ai.play.TrumpSurvival;
import mighty.game.action.Action;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.Joker;
import mighty.model.StandardCard;

/** 공개된 기루 서열로 조커 공격에 실을 점수와 남길 수비를 판단합니다. */
final class OppositionJokerPressure {

  private OppositionJokerPressure() {}

  static Optional<PlayDecision> lastCapture(View view, PlayFacts facts, List<Action> legal) {
    if (facts.allyWinning() || view.trickNumber().isFirst() || view.trickNumber().isLast()
        || view.contract().trump() == mighty.model.Trump.NO_TRUMP
        || !view.hand().contains(Joker.INSTANCE)) return Optional.empty();
    var joker = facts.winningActions().stream().filter(legal::contains)
        .filter(action -> action.card() instanceof Joker).findFirst();
    if (joker.isEmpty()) return Optional.empty();
    var plan = facts.board().planAfter(view, joker.get());
    if (plan.leadProspect() != mighty.ai.play.BoardInference.LeadProspect.OWN_SIDE) {
      return Optional.empty();
    }
    int needed = ContractFailurePressure.pointsToDefeat(view, facts);
    if (needed <= 0) return Optional.empty();
    var ordinaryWinners = PlaySupport.ordinary(facts.winningActions(), view);
    if (facts.trickPoints() >= needed && ordinaryWinners.stream().noneMatch(action ->
        facts.board().planAfter(view, action).leadProspect() == mighty.ai.play.BoardInference.LeadProspect.OWN_SIDE)) {
      return Optional.of(new PlayDecision(joker.get(), "조커로 지금 공약 실패에 필요한 점수를 확보합니다."));
    }

    // 다음 구에도 활성 조커를 쓸 수 있을 때만 마지막 승구의 시기를 늦춥니다.
    if (view.hand().size() < 3 || facts.trickPoints() >= needed) return Optional.empty();
    var declarer = view.context().declarer();
    var trumps = facts.cards().trumps();
    boolean drawingThreat = trumps.outside().stream()
        .anyMatch(card -> facts.locations().supportedHolder(declarer, card));
    boolean independentTrump = trumps.own().stream()
        .anyMatch(card -> new TrumpSurvival(view, facts).survives(card));
    if (!facts.board().opponentsControlRemainder(view, joker.get())
        && !(drawingThreat && trumps.likelyLastSide(declarer, facts) && !independentTrump)) {
      return Optional.empty();
    }
    long possibleFeeders = facts.remainingSeats().stream().filter(facts.teams()::isAlly)
        .filter(seat -> canAddPoint(facts, seat)).count();
    if (possibleFeeders >= needed - facts.trickPoints()
        || !canLoadLater(view, facts, needed)) {
      // 지금 구도 실패선을 채울 수 있어 공개 이력과 양립하는 후속 수 비교에 맡깁니다.
      return Optional.empty();
    }
    return facts.passingActions(PlaySupport.ordinary(legal, view)).stream()
        .filter(action -> action.card().points() == 0)
        .filter(action -> !facts.cards().isDesignatedFriendCard(action.card()))
        .min(facts.resources().supportOrder())
        .map(action -> new PlayDecision(action,
            "공개 기루상 조커가 마지막 회수 수단이고 이번 구로 실패선을 못 채워 다음 활성 구를 기다립니다.", true));
  }

  private static boolean canLoadLater(View view, PlayFacts facts, int needed) {
    if (needed < 2) return false;
    var declarer = view.context().declarer();
    var outside = facts.cards().outsideCards();
    // 후보는 실제 보유를 단정하지 않습니다. 남은 점수 탑과 추가 합법 지원의 여지를 함께 봅니다.
    return outside.stream().filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
        .filter(top -> top.points() > 0 && facts.isSuitTop(top))
        .filter(top -> facts.locations().possibleHolders(top).contains(declarer))
        .anyMatch(top -> {
          var seats = view.context().playOrder().seats().stream()
              .filter(seat -> !seat.equals(view.self()) && facts.teams().isAlly(seat)).toList();
          long support = seats.stream().filter(seat -> outside.stream()
              .filter(card -> !card.equals(top) && card.points() > 0)
              .filter(card -> facts.locations().possibleHolders(card).contains(seat))
              .anyMatch(card -> card instanceof StandardCard point && point.suit() == top.suit()
                  || facts.cards().isVoid(seat, top.suit()))).count();
          return 1 + support >= needed;
        });
  }

  private static boolean canAddPoint(PlayFacts facts, mighty.game.Seat seat) {
    return facts.cards().outsideCards().stream().filter(card -> card.points() > 0)
        .anyMatch(card -> facts.locations().mayPlay(seat, card, facts.conditions()));
  }

  static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> legal) {
    var winner = facts.currentWinner().orElseThrow();
    var capture =
        facts.winningActions().stream()
            .filter(legal::contains)
            .filter(a -> a.card() instanceof Joker)
            .filter(
                a ->
                    facts.board().planAfter(view, a).leadProspect()
                        == mighty.ai.play.BoardInference.LeadProspect.OWN_SIDE)
            .findFirst();
    if (!facts.allyWinning()
        && capture.isPresent()
        && (facts.trickPoints() >= 2
            || facts.trickPoints() == 1
                && facts.remainingSeats().stream().anyMatch(facts.teams()::isAlly))
        && PlaySupport.ordinary(facts.winningActions(), view).isEmpty()) {
      return Optional.of(
          new PlayDecision(capture.get(), "여당의 지원 점수를 조커로 회수하고 뒤 아군의 특수 카드는 팀 패배 위험과 구분합니다."));
    }
    boolean trumpLead = view.contract().trump().matches(facts.conditions().leadSuit());
    var alliedBehind =
        new java.util.HashSet<>(
            facts.remainingSeats().stream().filter(facts.teams()::isLikelyAlly).toList());
    var possibleJokerHolders = facts.locations().possibleHolders(Joker.INSTANCE);
    boolean inferredJokerBehind = facts.joker().likelyAt(alliedBehind)
        || !possibleJokerHolders.isEmpty() && alliedBehind.containsAll(possibleJokerHolders);
    if ((!trumpLead && !inferredJokerBehind)
        || !(winner.action().card() instanceof StandardCard top)
        || !facts.isSuitTop(top)) {
      return Optional.empty();
    }
    var mighty = Rules.mighty(view.contract().trump());
    boolean mightyOutside = facts.cards().outsideCards().contains(mighty);
    boolean allyBehind = facts.remainingSeats().stream().anyMatch(facts.teams()::isAlly);
    // 프렌드가 잡은 점수 구에는 조커 후보가 아직 낼 차례가 남았다는 근거가 있을 때만 얹습니다.
    boolean friendWinningWithJokerBehind =
        inferredJokerBehind
            && facts.trickPoints() > 0
            && facts.teams().friendSeat().filter(winner.seat()::equals).isPresent();
    if ((!winner.seat().equals(view.context().declarer()) && !friendWinningWithJokerBehind)
        || mightyOutside
        || !allyBehind
        || !PlaySupport.ordinary(facts.winningActions(), view).isEmpty()
        || facts.cards().isDesignatedFriendCard(Joker.INSTANCE)
        || !facts.cards().outsideCards().contains(Joker.INSTANCE)
        || Rules.strength(Joker.INSTANCE, facts.conditions())
            <= Rules.strength(top, facts.conditions())
        || (!inferredJokerBehind && jokerLikelyOnDeclarerTeam(view, facts))) {
      return Optional.empty();
    }
    var ownTrump = facts.cards().trumps().own();
    var survival = new TrumpSurvival(view, facts);
    var pressure = new DeclarerPressure(view, facts);
    boolean canSetWithOneMore = inferredJokerBehind
        && facts.trickPoints() > 0
        && ContractFailurePressure.pointsToDefeat(view, facts) == facts.trickPoints() + 1;
    long pointsInHand = view.hand().stream().mapToInt(card -> card.points()).sum();
    return PlaySupport.ordinary(legal, view).stream()
        .filter(a -> a.card().points() > 0)
        .filter(
            a -> {
              var card = (StandardCard) a.card();
              if (view.contract().trump().matches(card.suit())) {
                return (canSetWithOneMore || ownTrump.size() <= 2)
                    && !facts.isSuitTop(card) && !survival.survives(card);
              }
              return canSetWithOneMore
                  || ownTrump.isEmpty() && pointsInHand >= 3 && !pressure.defense(card);
            })
        .filter(a -> !facts.winningActions().contains(a))
        .min(Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()))
        .map(a -> new PlayDecision(a, canSetWithOneMore
            ? "뒤 야당 조커의 공개 위치 근거가 있어 공약 실패선까지 한 점을 보탭니다."
            : "뒤 야당이 조커로 받을 수 있어 보존 가치가 낮은 점수 한 장을 지원합니다.", true));
  }

  static boolean jokerLikelyOnDeclarerTeam(View view, PlayFacts facts) {
    var seats = new java.util.HashSet<mighty.game.Seat>();
    seats.add(view.context().declarer());
    facts.teams().friendSeat().ifPresent(seats::add);
    seats.addAll(facts.behavior().likelyFriends());
    return facts.joker().likelyAt(seats);
  }
}
