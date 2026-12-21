package mighty.ai.play;

import java.util.*;
import mighty.game.Role;
import mighty.game.action.*;
import mighty.game.friend.CardFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.Joker;
import mighty.model.Rank;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** 자기 조커를 죽이지 않으며, 합법인 선에서 미소모 외부 조커의 시점을 강제합니다. */
public final class JokerCallPlan {

  private JokerCallPlan() {}

  static PlayDecision preserveOppositionCall(
      PlayDecision selected, View view, PlayFacts facts, List<Action> legal) {
    var gun = Rules.gun(view.contract().trump());
    if (view.role() != Role.OPPOSITION
        || view.contract().trump() != Trump.NO_TRUMP
        || view.trickNumber().value() >= mighty.game.TrickNumber.LAST - 1
        || !(selected.action() instanceof StandardPlay low) || low.call() || !low.card().equals(gun)
        || !facts.cards().outsideCards().contains(Joker.INSTANCE)
        || facts.locations().possibleHolders(Joker.INSTANCE).stream().allMatch(facts.teams()::isAlly)) {
      return selected;
    }
    var resources = facts.resources();
    boolean leading = view.trick().isEmpty();
    boolean winning = facts.winningActions().contains(low);
    return legal.stream().filter(StandardPlay.class::isInstance).map(StandardPlay.class::cast)
        .filter(other -> !other.call() && !other.card().equals(gun)
            && other.card().suit() == gun.suit() && other.card().points() == gun.points())
        .filter(other -> leading || facts.winningActions().contains(other) == winning)
        .filter(other -> !leading && !winning
            || facts.cards().outsideCards(gun.suit()).stream().noneMatch(card ->
                card.rank().value() > gun.rank().value()
                    && card.rank().value() < other.card().rank().value()))
        .filter(other -> resources.exposure(other).compareTo(resources.exposure(low)) <= 0
            && resources.forcedPointExposure(other) <= resources.forcedPointExposure(low))
        .filter(other -> facts.board().planAfter(view, other).leadProspect()
            == facts.board().planAfter(view, low).leadProspect())
        .min(Comparator.comparingInt(other -> other.card().rank().value()))
        .map(other -> new PlayDecision(other,
            "같은 구 결과를 내는 일반 카드가 있어 미출 조커를 부를 콜 카드를 남깁니다.", true))
        .orElse(selected);
  }

  /** 초구를 확보 중인 주공의 다음 콜에 지정 카드로 응답할 길을 남깁니다. */
  static boolean openingCallFriendMayDiscardJoker(View view, PlayFacts facts) {
    var trump = view.contract().trump();
    var gun = Rules.gun(trump);
    if (view.role() != Role.FRIEND
        || !view.trickNumber().isFirst()
        || !view.hand().contains(Joker.INSTANCE)
        // 마이티도 들고 있다면 콜을 마이티로 받을 수 있어 초구에 조커를 버릴 이유가 없습니다.
        || view.hand().contains(Rules.mighty(trump))
        || !(view.friendSelection() instanceof CardFriend friend)
        || !(friend.card() instanceof StandardCard target)
        || target.suit() != gun.suit()
        || !view.hand().contains(target)
        || target.rank().value() <= gun.rank().value()) {
      return false;
    }
    var declarer = view.context().declarer();
    // 노기루의 클로버 상위 지정은 주공이 초구 후 콜로 찾는 신호다.
    // 마이티가 주공 손에 있을 수 있어도 공개 정보만으로 초구 확정은 불가능하다.
    if (trump == Trump.NO_TRUMP && !view.hand().contains(gun)
        && !view.trick().isEmpty() && view.trick().get(0).seat().equals(declarer)
        && facts.conditions().leadSuit() != gun.suit()
        && (target.rank() == Rank.ACE || target.rank() == Rank.KING)
        && facts.locations().possibleHolders(gun).contains(declarer)) return true;
    if (!facts.isSuitTop(target)) return false;
    return facts.currentWinner()
            .filter(play -> play.seat().equals(declarer))
            .filter(play -> facts.isSecured(play)
                || trump != Trump.NO_TRUMP
                    && play.equals(view.trick().get(0))
                    && play.action().card() instanceof StandardCard opening
                    && opening.rank() == Rank.ACE
                    && facts.isSuitTop(opening))
            .isPresent()
        && facts.locations().supportedHolder(declarer, gun);
  }

  /** 초구에 무효 조커가 소진됐어도 지정 카드를 찾는 2구 콜은 진행합니다. */
  public static Optional<Action> continueCallFriendOpening(
      View view, PlayFacts facts, List<Action> legal) {
    var gun = Rules.gun(view.contract().trump());
    if (view.role() != Role.DECLARER
        || view.trickNumber().value() != 2
        || !(view.context().friendStatus() instanceof UnrevealedFriend)
        || !(view.friendSelection() instanceof CardFriend friend)
        || !(friend.card() instanceof StandardCard target)
        || target.suit() != gun.suit()
        || target.rank().value() <= gun.rank().value()
        || !facts.isSuitTop(target)) {
      return Optional.empty();
    }
    var holders = facts.locations().possibleHolders(target);
    boolean possibleFriendDiscarded =
        view.context().history().stream()
            .flatMap(trick -> trick.cards().stream())
            .anyMatch(
                play ->
                    play.action().card() instanceof Joker
                        && !play.seat().equals(view.self())
                        && holders.contains(play.seat()));
    return possibleFriendDiscarded ? legalCall(view, legal) : Optional.empty();
  }

  public static Optional<Action> call(View view, PlayFacts facts, List<Action> legal) {
    if (!view.trick().isEmpty()
        || view.hand().contains(Joker.INSTANCE)
        || !facts.cards().outsideCards().contains(Joker.INSTANCE)) {
      return Optional.empty();
    }
    if (view.role() == mighty.game.Role.DECLARER
        && view.trickNumber().isFirst()
        && view.friendSelection() instanceof mighty.game.friend.CardFriend friend
        && friend.card().equals(Rules.mighty(view.contract().trump()))) {
      return Optional.empty();
    }
    if (view.role() == mighty.game.Role.FRIEND
        && view.contract().trump() == mighty.model.Trump.NO_TRUMP) return Optional.empty();
    if (view.role() == Role.OPPOSITION
        && view.contract().trump() == Trump.NO_TRUMP
        && facts.joker().likelyHeldByOpposition()) {
      return Optional.empty();
    }
    if (view.role() == mighty.game.Role.DECLARER
        && view.friendSelection() instanceof mighty.game.friend.CardFriend friend
        && friend.card() instanceof Joker) {
      return Optional.empty();
    }
    var available = legalCall(view, legal);
    if (available.isEmpty()) return Optional.empty();
    if (view.role() == Role.OPPOSITION && view.contract().trump() == Trump.NO_TRUMP
        && hasVoidPressureWithoutCall(view, facts, legal)
        && !opensSideWinnerAfterCall(view, facts, legal)) {
      return Optional.empty();
    }
    if (view.role() == Role.OPPOSITION && view.contract().trump() != Trump.NO_TRUMP) {
      var outlook = outlook(view, facts, available.get());
      // 유효한 콜 후보가 있다는 사실만으로 선을 넘기거나 아군 조커를 소모시키지 않습니다.
      if (outlook.alliedJokerSupported()
          || (!outlook.enemyJokerSupported()
              && !outlook.establishesDefense()
              && outlook.concedesLead()
              && !canDefendByRuffingAfterCall(view, facts, legal, outlook))) {
        return Optional.empty();
      }
    }
    return available;
  }

  private static boolean hasVoidPressureWithoutCall(View view, PlayFacts facts, List<Action> legal) {
    var continuation = new TrickContinuation(view, facts);
    return PlaySupport.ordinary(legal, view).stream()
        .map(StandardPlay.class::cast)
        .filter(play -> !play.call())
        .anyMatch(play -> facts.cards().isVoid(view.context().declarer(), play.card().suit())
            && continuation.opposingLeadAfter(play).filter(lead -> !lead.counterRisk()).isEmpty());
  }

  private static boolean opensSideWinnerAfterCall(View view, PlayFacts facts, List<Action> legal) {
    if (!outlook(view, facts, legalCall(view, legal).orElseThrow()).enemyJokerSupported()) return false;
    return PlaySupport.ordinary(legal, view).stream()
        .map(StandardPlay.class::cast)
        .filter(play -> !play.call() && play.card().points() > 0 && facts.isSuitTop(play.card()))
        .filter(play -> !facts.isMasterLead(play))
        .anyMatch(play -> {
          var conditions = Rules.conditionsFor(view.contract().trump(), view.trickNumber(), play);
          int strength = Rules.strength(play.card(), conditions);
          return facts.cards().outsideCards().stream().filter(card -> !(card instanceof Joker))
              .noneMatch(card -> Rules.strength(card, conditions) > strength);
        });
  }

  private static boolean canDefendByRuffingAfterCall(
      View view, PlayFacts facts, List<Action> legal, CallOutlook outlook) {
    var trumps = facts.cards().trumps();
    if (outlook.guardedPoints() == 0 || outlook.ordinaryThreats() > trumps.own().size()) {
      return false;
    }
    boolean hasRuffSuit =
        Arrays.stream(mighty.model.Suit.values())
            .filter(suit -> !view.contract().trump().matches(suit))
            .filter(suit -> facts.locations().countRange(view.self(), suit).maximum() == 0)
            .anyMatch(suit -> facts.cards().outsideCount(suit) > 0);
    if (!hasRuffSuit) {
      return false;
    }
    var continuation = new TrickContinuation(view, facts);
    // 조커를 빼면 남은 점수 기루로 간할 길이 있고, 그 전에 쓸 안전한 사이드 상위가 없습니다.
    return PlaySupport.ordinary(legal, view).stream()
        .filter(action -> action instanceof StandardPlay play && !play.call())
        .map(action -> (mighty.model.StandardCard) action.card())
        .filter(card -> !view.contract().trump().matches(card.suit()))
        .noneMatch(card -> facts.isSuitTop(card) && !continuation.enemyRuffRisk(card.suit()));
  }

  public record CallOutlook(
      boolean enemyJokerSupported,
      boolean alliedJokerSupported,
      boolean establishesDefense,
      int ordinaryThreats,
      int guardedPoints,
      boolean concedesLead) {}

  public static Optional<Action> legalCall(View view, List<Action> legal) {
    return legal.stream()
        .filter(
            a ->
                a instanceof StandardPlay p
                    && p.call()
                    && p.card().equals(Rules.gun(view.contract().trump())))
        .findFirst();
  }

  public static CallOutlook outlook(View view, PlayFacts facts, Action call) {
    Set<mighty.game.Seat> enemies = new HashSet<>();
    for (var seat : view.context().playOrder().seats())
      if (!facts.teams().isAlly(seat)) enemies.add(seat);
    var own = facts.cards().trumps().own();
    var high = own.stream().max(Comparator.comparingInt(c -> c.rank().value()));
    int ordinary =
        high.map(
                top ->
                    (int)
                        facts.cards().trumps().outside().stream()
                            .filter(c -> c.rank().value() > top.rank().value())
                            .count())
            .orElse(0);
    int mighty =
        facts.cards().outsideCards().contains(Rules.mighty(view.contract().trump())) ? 1 : 0;
    int guarded = (int) own.stream().filter(c -> c.points() > 0).count();
    boolean defensive = high.isPresent() && guarded > 0 && own.size() > ordinary + mighty;
    boolean concedes = !facts.isMasterLead(call);
    if (view.role() == Role.OPPOSITION && view.contract().trump() != Trump.NO_TRUMP) {
      var target = facts.joker().oppositionCallTarget();
      return new CallOutlook(
          target == JokerBelief.CallTarget.DECLARER_TEAM_BY_LOCATION
              || target == JokerBelief.CallTarget.DECLARER_TEAM_LIKELY,
          target == JokerBelief.CallTarget.OPPOSITION_BY_LOCATION
              || target == JokerBelief.CallTarget.OPPOSITION_LIKELY,
          defensive,
          ordinary,
          guarded,
          concedes);
    }
    return new CallOutlook(
        facts.joker().likelyAt(enemies),
        facts
            .joker()
            .likelyAt(
                view.context().playOrder().seats().stream()
                    .filter(facts.teams()::isAlly)
                    .collect(java.util.stream.Collectors.toSet())),
        defensive,
        ordinary,
        guarded,
        concedes);
  }

  /** 노기루 프렌드는 콜을 선언하지 않고 총을 공개 폐기해 주공의 조커 회수 경로를 지킵니다. */
  public static Optional<PlayDecision> discardFriendlyGun(
      View view, PlayFacts facts, List<Action> legal) {
    if (view.role() != mighty.game.Role.FRIEND
        || view.contract().trump() != mighty.model.Trump.NO_TRUMP
        || !facts.joker().normalNoTrumpAssumption()
        || view.trick().isEmpty()
        || !facts.allyWinning()) return Optional.empty();
    var winner = facts.currentWinner().orElseThrow();
    boolean onlyAssumedJoker =
        facts.cards().outsideCards().stream()
            .filter(
                c ->
                    Rules.strength(c, facts.conditions())
                        > Rules.strength(winner.action().card(), facts.conditions()))
            .allMatch(c -> c instanceof Joker);
    if (!facts.isSecured(winner) && !onlyAssumedJoker) return Optional.empty();
    return legal.stream()
        .filter(
            a ->
                a instanceof StandardPlay p
                    && !p.call()
                    && p.card().equals(Rules.gun(view.contract().trump())))
        .findFirst()
        .map(a -> new PlayDecision(a, "콜 선언 없이 총을 버려 주공의 조커를 위협할 수단이 제거됐음을 공개합니다."));
  }

  /** 총을 쓸 수 있도록 초구의 자력 승리를 먼저 확보합니다. 조커프·초구프 계획은 별도입니다. */
  public static Optional<Action> openingWinner(View view, PlayFacts facts, List<Action> legal) {
    if (view.role() != mighty.game.Role.DECLARER
        || !view.trickNumber().isFirst()
        || view.hand().contains(Joker.INSTANCE)
        || !view.hand().contains(Rules.gun(view.contract().trump()))
        || !facts.cards().outsideCards().contains(Joker.INSTANCE)
        || view.friendSelection() == mighty.game.friend.SpecialFriend.FIRST_TRICK
        || view.friendSelection() instanceof mighty.game.friend.CardFriend friend
            && friend.card() instanceof Joker) {
      return Optional.empty();
    }
    return PlaySupport.ordinary(legal, view).stream()
        .filter(a -> a instanceof StandardPlay play && !play.call())
        .filter(
            a -> !view.contract().trump().matches(((mighty.model.StandardCard) a.card()).suit()))
        .filter(
            a ->
                !(view.friendSelection() instanceof mighty.game.friend.CardFriend friend
                        && friend.card().equals(Rules.mighty(view.contract().trump())))
                    || ((mighty.model.StandardCard) a.card()).rank() == mighty.model.Rank.ACE)
        .filter(
            a -> !a.card().equals(Rules.gun(view.contract().trump())) && facts.isSuitTop(a.card()))
        .min(Comparator.comparingInt(a -> ((mighty.model.StandardCard) a.card()).rank().value()));
  }
}
