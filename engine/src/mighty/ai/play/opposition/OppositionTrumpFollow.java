package mighty.ai.play.opposition;

import java.util.*;
import mighty.ai.play.*;
import mighty.game.Seat;
import mighty.game.action.*;
import mighty.game.friend.CardFriend;
import mighty.game.friend.NoFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.*;

/** 야당 기루 후수: 다음 공격 보존과 지금 확보할 점수를 원래 순서로 비교합니다. */
final class OppositionTrumpFollow {

  static Optional<PlayDecision> connectedControl(View view, PlayFacts facts, List<Action> legal) {
    if (facts.allyWinning() || !view.contract().trump().matches(facts.conditions().leadSuit())
        || !view.trick().get(0).seat().equals(view.context().declarer())
        || view.trick().get(0).action().card().points() != 0) return Optional.empty();
    var secured = facts.winningActions().stream().filter(legal::contains)
        .filter(action -> action.card() instanceof StandardCard card
            && view.contract().trump().matches(card.suit())
            && !card.equals(Rules.mighty(view.contract().trump())))
        .sorted(Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value())).toList();
    for (int i = 0; i + 1 < secured.size(); i++) {
      var low = secured.get(i);
      var high = secured.get(i + 1);
      var lower = (StandardCard) low.card();
      var higher = (StandardCard) high.card();
      if (low.card().points() == high.card().points() && facts.isSuitTop(higher)
          && facts.cards().outsideCards(lower.suit()).stream().noneMatch(card ->
              card.rank().value() > lower.rank().value()
                  && card.rank().value() < higher.rank().value())
          && facts.isSecured(new mighty.game.trick.PublicPlay(view.self(), low))
          && facts.isSecured(new mighty.game.trick.PublicPlay(view.self(), high))) {
        return Optional.of(new PlayDecision(low,
            "연속 상위 기루 중 낮은 카드로 같은 승구를 잡고 최고 기루를 남깁니다.", true));
      }
    }
    return Optional.empty();
  }

  static PlayDecision choose(View view, PlayFacts facts, List<Action> legal) {
    List<Action> trumps =
        PlaySupport.ordinary(legal, view).stream()
            .filter(a -> view.contract().trump().matches(((StandardCard) a.card()).suit()))
            .toList();
    if (trumps.isEmpty()) {
      return FollowStrategy.choose(view, facts, legal);
    }
    List<Action> low = trumps.stream().filter(a -> a.card().points() == 0).toList();
    var winner = facts.currentWinner().orElseThrow();
    boolean specialOutside =
        facts.cards().outsideCards().contains(Rules.mighty(view.contract().trump()))
            || facts.cards().outsideCards().contains(Joker.INSTANCE);
    boolean specialBehind = specialCanBeHeldBehind(view, facts);
    boolean pressureAlready =
        winner.action().card().points() > 0
            || winner.action().card().equals(Rules.mighty(view.contract().trump()))
            || winner.action().card() instanceof Joker;
    List<Action> winners = facts.winningActions().stream().filter(trumps::contains).toList();
    var survival = new TrumpSurvival(view, facts);
    var highest =
        trumps.stream()
            .map(a -> (StandardCard) a.card())
            .max(Comparator.comparingInt(c -> c.rank().value()))
            .orElseThrow();
    int points = facts.trickPoints();
    // 이기는 카드끼리 비교하기 전에 낮게 따라 뒤 야당에게 맡길 대안을 포함합니다.
    var continuation = new TrickContinuation(view, facts).alliedTrumpFollowBehind();
    if (!facts.allyWinning()
        && !low.isEmpty()
        && !winners.isEmpty()
        && continuation.isPresent()
        && !specialBehind
        && facts.trickPoints() == 0
        && winners.stream()
            .noneMatch(a -> facts.board().planAfter(view, a).pointsNeededToSet().orElse(1) == 0)
        && continuation.get().card().points() == 0
        && facts.isSuitTop(highest)) {
      return new PlayDecision(
          PlaySupport.cheapest(low, view), "뒤 야당의 일반 승리 가능성을 남기고 독립적인 최고 기루를 보존합니다.", true);
    }
    var jokerRequestDefense = defendJokerRequest(view, facts, trumps, low, highest);
    if (jokerRequestDefense.isPresent()) {
      return jokerRequestDefense.get();
    }
    // 여분의 점수 기루로 현재 승리를 요구하고 가장 높은 공격 수단은 남깁니다.
    var cheaperPoint =
        winners.stream()
            .filter(a -> a.card().points() > 0)
            .filter(a -> !a.card().equals(highest))
            .toList();
    if (!facts.allyWinning()
        && !cheaperPoint.isEmpty()
        && (points > 0 || !survival.survives(highest))) {
      return new PlayDecision(
          PlaySupport.cheapest(cheaperPoint, view), "낮은 점수 기루로 현재 승리를 요구하고 최고 기루는 다음 공격에 남깁니다.");
    }
    // 뒤 주공이 중간 점수로 선을 얻지 못하게 하되 독립 승리 한 장과 받침을 남깁니다.
    if (facts.remainingSeats().contains(view.context().declarer())
        && !facts.cards().outsideCards().contains(Rules.mighty(view.contract().trump()))
        && facts.cards().outsideCards().contains(Joker.INSTANCE)
        && !low.isEmpty()
        && !facts.isSuitTop(winner.action().card())) {
      var tops =
          winners.stream().filter(a -> facts.isSuitTop(a.card()) && a.card().points() > 0).toList();
      if (tops.size() >= 2) {
        return new PlayDecision(
            PlaySupport.cheapest(tops, view), "연결 탑의 낮은 점수로 뒤 주공의 중간 승리를 막고 최고 탑과 받침을 남깁니다.");
      }
    }
    // 첫 순회의 적은 점수는 특수카드가 빠진 안전한 최고 기루로 나중에 크게 잡을 수 있습니다.
    boolean firstRound =
        view.context().history().stream()
            .noneMatch(
                t ->
                    view.contract()
                        .trump()
                        .matches(
                            Rules.conditionsFor(
                                    view.contract().trump(), t.number(), t.cards().get(0).action())
                                .leadSuit()));
    if (!facts.allyWinning()
        && firstRound
        && points <= 1
        && !specialOutside
        && !low.isEmpty()
        && !winner.seat().equals(view.context().declarer())
        && facts.isSuitTop(highest)
        && survival.survives(highest)) {
      return new PlayDecision(
          PlaySupport.cheapest(low, view), "첫 기루 순회의 작은 점수에는 안전하게 남을 최고 기루를 숨겨 이후 점수 트릭을 노립니다.");
    }
    if (points >= 2 && !facts.allyWinning() && !winners.isEmpty()) {
      return new PlayDecision(
          PlaySupport.cheapest(winners, view), "자기 점수까지 세 점 이상 확보할 기회이므로 장수 보존보다 실제 승리를 우선합니다.");
    }
    // 현재 여당을 확실히 잡을 수 있는 기회는 장수 보존 규칙보다 먼저 처리합니다.
    var secured =
        winners.stream()
            .filter(a -> facts.isSecured(new mighty.game.trick.PublicPlay(view.self(), a)))
            .toList();
    if (!facts.allyWinning() && !secured.isEmpty()) {
      Action certain = PlaySupport.cheapest(secured, view);
      Action selected = compareWinningTrumps(view, facts, winners, certain);
      if (!selected.equals(certain)) {
        return new PlayDecision(selected, "뒤자리 역전 위험과 다음 수비 가치를 비교해 높은 기루를 남깁니다.", true);
      }
      return new PlayDecision(certain, "확보 가능한 승리를 보존 규칙으로 포기하지 않습니다.");
    }
    if (!low.isEmpty() && facts.allyWinning() && pressureAlready) {
      return new PlayDecision(
          PlaySupport.cheapest(low, view), "동료가 이미 점수 기루로 압박하므로 높은 수비를 겹치지 않습니다.");
    }
    // 버틸 길이가 없는 중간 점수로 압박하되, 남은 일반 최상위권은 다음 공격에 남깁니다.
    if (!low.isEmpty() && !pressureAlready && specialBehind && !survival.survives(highest)) {
      var pressure =
          trumps.stream()
              .filter(a -> a.card().points() > 0)
              .filter(a -> !survival.survives((StandardCard) a.card()))
              .filter(a -> !facts.isSuitTop(a.card()))
              .min(Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()));
      if (pressure.isPresent()) {
        return new PlayDecision(pressure.get(), "장수로 지키기 어려운 중간 점수 기루로 뒤 여당의 상위 사용을 압박합니다.");
      }
    }
    // A/K 고정 분기 대신 Q/J도 같은 장수와 남은 위협 수로 수비 가치를 판단합니다.
    if (!low.isEmpty() && survival.threatsAbove(highest) > 0 && survival.survives(highest)) {
      return new PlayDecision(
          PlaySupport.cheapest(low, view), "남은 상위 소모를 버틸 기루 장수이므로 높은 공격 수단을 보존합니다.");
    }
    if (!facts.allyWinning()) {
      if (!winners.isEmpty()) {
        return new PlayDecision(
            PlaySupport.cheapest(winners, view), "남은 카드에 대응하는 최소 기루로 잡고 더 높은 수비 카드를 남깁니다.");
      }
    }
    return new PlayDecision(PlaySupport.cheapest(trumps, view), "따라야 하는 기루 중 손실이 작은 카드부터 냅니다.");
  }

  /** 조커를 요구하는 낮은 기루에는 뒤 야당과 압박을 분담하고 자기 상위를 남깁니다. */
  private static Optional<PlayDecision> defendJokerRequest(
      View view, PlayFacts facts, List<Action> trumps, List<Action> low, StandardCard highest) {
    var declarer = view.context().declarer();
    var lead = view.trick().get(0);
    var remaining = facts.remainingSeats();
    var winner = facts.currentWinner().orElseThrow();
    int jokerStrength = Rules.strength(Joker.INSTANCE, facts.conditions());
    if (low.isEmpty()
        || highest.points() == 0
        || !lead.seat().equals(declarer)
        || lead.action().card().points() != 0
        || !(view.friendSelection() instanceof CardFriend friend && friend.card() instanceof Joker)
        || jokerStrength <= Rules.strength(highest, facts.conditions())
        || jokerStrength <= Rules.strength(winner.action().card(), facts.conditions())
        || facts.cards().outsideCards().contains(Rules.mighty(view.contract().trump()))
        || !facts.cards().outsideCards().contains(Joker.INSTANCE)) {
      return Optional.empty();
    }
    var holders = facts.locations().possibleHolders(Joker.INSTANCE);
    if (remaining.stream().noneMatch(holders::contains)) {
      return Optional.empty();
    }
    var history = view.context().history();
    boolean clearedMightyToAsk =
        !history.isEmpty()
            && history
                .get(history.size() - 1)
                .cards()
                .get(0)
                .action()
                .card()
                .equals(Rules.mighty(view.contract().trump()))
            && history.get(history.size() - 1).leader().equals(declarer)
            && history.get(history.size() - 1).winner().equals(declarer);
    if (!clearedMightyToAsk && !facts.joker().likelyAt(Set.copyOf(remaining))) {
      return Optional.empty();
    }

    var cheapest = PlaySupport.cheapest(low, view);
    if (!winner.seat().equals(declarer) && winner.action().card().points() > 0) {
      return Optional.of(new PlayDecision(cheapest, "앞자리에서 이미 점수 기루로 조커를 압박해 상위를 겹치지 않습니다."));
    }
    // 뒤 한 자리가 일반 기루로도 받을 수 있으면, 그 카드까지 넘는 최소 기루로 조커를 요구합니다.
    if (remaining.size() == 1) {
      var last = remaining.get(0);
      int lowWinner =
          Math.max(
              Rules.strength(winner.action().card(), facts.conditions()),
              Rules.strength(cheapest.card(), facts.conditions()));
      int ordinaryReply =
          facts.cards().trumps().outside().stream()
              .filter(card -> facts.locations().possibleHolders(card).contains(last))
              .mapToInt(card -> Rules.strength(card, facts.conditions()))
              .max()
              .orElse(lowWinner);
      if (ordinaryReply > lowWinner) {
        var pressure =
            trumps.stream()
                .filter(action -> Rules.strength(action.card(), facts.conditions()) > ordinaryReply)
                .min(Comparator.comparingInt(action -> PlaySupport.cost(action, view)));
        if (pressure.isPresent()) {
          return Optional.of(
              new PlayDecision(
                  pressure.get(), "뒤 프렌드가 일반 기루로 받아 갈 수 있어 이를 넘는 최소 기루로 조커를 압박합니다.", true));
        }
      }
      return Optional.empty();
    }

    // 조커 압박을 뒤에 맡길 수 있으면 자기 받침으로 감당할 수 있는 일반 상위만 따집니다.
    long higherOrdinary =
        facts.cards().trumps().outside().stream()
            .filter(other -> other.rank().value() > highest.rank().value())
            .count();
    if (higherOrdinary > 0 && low.size() >= higherOrdinary) {
      return Optional.of(
          new PlayDecision(cheapest, "낮은 기루로 외부 일반 상위를 따라갈 수 있어 점수 기루를 다음 공격에 남깁니다."));
    }
    return Optional.empty();
  }

  private static Action compareWinningTrumps(
      View view, PlayFacts facts, List<Action> winners, Action certain) {
    if (winners.size() < 2 || view.context().friendStatus() instanceof UnrevealedFriend) {
      return certain;
    }
    var opponents =
        view.context().playOrder().seats().stream()
            .filter(seat -> !facts.teams().isAlly(seat))
            .toList();
    var behind = facts.remainingSeats().stream().filter(opponents::contains).toList();
    var resources = facts.resources();
    int certainCost = resources.preservationCost(certain.card());
    double certainFutureRisk = overtakeExposure(view, facts, certain, opponents);
    return winners.stream()
        .filter(
            candidate ->
                candidate.equals(certain)
                    || resources.preservationCost(candidate.card()) < certainCost)
        .min(
            Comparator.<Action>comparingDouble(
                    candidate -> {
                      if (candidate.equals(certain)) return 0;
                      double now = overtakeExposure(view, facts, candidate, behind);
                      double later = overtakeExposure(view, facts, candidate, opponents);
                      double pointsAtRisk = now * (facts.trickPoints() + candidate.card().points());
                      // 선을 지켰을 때 남긴 높은 기루가 막아 주는 자기 점수의 위험만 반영합니다.
                      double preservation =
                          (1 - now) * (later - certainFutureRisk) * certain.card().points();
                      return pointsAtRisk - preservation;
                    })
                .thenComparingInt(candidate -> resources.preservationCost(candidate.card())))
        .orElseThrow();
  }

  private static double overtakeExposure(
      View view, PlayFacts facts, Action candidate, List<Seat> seats) {
    int strength = Rules.strength(candidate.card(), facts.conditions());
    double exposure = 0;
    for (Card card : facts.cards().outsideCards()) {
      if (Rules.strength(card, facts.conditions()) <= strength) continue;
      var holders =
          facts.locations().possibleHolders(card).stream()
              .sorted(Comparator.comparingInt(Seat::index))
              .toList();
      double all = 0;
      double exposed = 0;
      for (Seat holder : holders) {
        double weight = facts.locations().behavioralWeight(holder, card);
        all += weight;
        if (seats.contains(holder)) exposed += weight;
      }
      if (all > 0) exposure += exposed / all;
    }
    // 여러 상위의 동시 보유를 독립 사건으로 가정하지 않고 노출 합의 상한만 사용합니다.
    return Math.min(1, exposure);
  }

  private static boolean specialCanBeHeldBehind(View view, PlayFacts facts) {
    var outside = facts.cards().outsideCards();
    boolean mightyOutside = outside.contains(Rules.mighty(view.contract().trump()));
    boolean jokerOutside = outside.contains(Joker.INSTANCE);
    if (!mightyOutside && !jokerOutside) {
      return false;
    }
    var knownFriend = facts.teams().friendSeat();
    boolean friendUnrevealed =
        !(view.context().friendStatus() instanceof NoFriend) && knownFriend.isEmpty();
    return facts.remainingSeats().stream()
        .filter(seat -> facts.cards().trumps().remainingHand(seat) > 0)
        .filter(
            seat ->
                seat.equals(view.context().declarer())
                    || knownFriend.filter(seat::equals).isPresent()
                    || (friendUnrevealed && !seat.equals(view.context().declarer())))
        .anyMatch(
            seat ->
                jokerOutside
                    || (mightyOutside
                        && !facts
                            .cards()
                            .isVoid(seat, Rules.mighty(view.contract().trump()).suit())));
  }
}
