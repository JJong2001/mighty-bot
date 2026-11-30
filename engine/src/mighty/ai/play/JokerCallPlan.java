package mighty.ai.play;

import java.util.*;
import mighty.game.action.*;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.Joker;

/** 자기 조커를 죽이지 않으며, 합법인 선에서 미소모 외부 조커의 시점을 강제합니다. */
public final class JokerCallPlan {

  private JokerCallPlan() {}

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
    if (view.role() == mighty.game.Role.OPPOSITION && facts.joker().likelyHeldByOpposition()) {
      return Optional.empty();
    }
    if (view.role() == mighty.game.Role.DECLARER
        && view.friendSelection() instanceof mighty.game.friend.CardFriend friend
        && friend.card() instanceof Joker) {
      return Optional.empty();
    }
    var available = legalCall(view, legal);
    if (available.isEmpty()) return Optional.empty();
    if (view.role() == mighty.game.Role.OPPOSITION
        && view.contract().trump() != mighty.model.Trump.NO_TRUMP) {
      var outlook = outlook(view, facts, available.get());
      boolean alternative =
          PlaySupport.ordinary(legal, view).stream()
              .anyMatch(
                  a ->
                      !a.equals(available.get())
                          && !view.contract()
                              .trump()
                              .matches(((mighty.model.StandardCard) a.card()).suit())
                          && facts.isSuitTop(a.card())
                          && !new TrickContinuation(view, facts)
                              .enemyRuffRisk(((mighty.model.StandardCard) a.card()).suit()));
      if (!outlook.enemyJokerSupported()
          && !outlook.establishesDefense()
          && outlook.concedesLead()
          && alternative) return Optional.empty();
    }
    return available;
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
    boolean concedes = !view.hand().contains(Rules.mighty(view.contract().trump()));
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
