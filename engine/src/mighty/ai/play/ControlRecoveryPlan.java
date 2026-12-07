package mighty.ai.play;

import java.util.*;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.action.JokerLead;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** 이번 회수와 다음 문양 소진을 연결하는 여야 공통 판단입니다. */
public final class ControlRecoveryPlan {

  private ControlRecoveryPlan() {}

  public record RecoveryRoute(
      Card card, boolean needsReturn, boolean callVulnerable, boolean canBeOvertaken) {}

  public record DevelopmentRecovery(Suit suit, int cardsToUse, List<RecoveryRoute> routes) {
    public DevelopmentRecovery {
      routes = List.copyOf(routes);
    }

    public boolean hasUsableRoute() {
      return routes.stream().anyMatch(r -> !r.callVulnerable());
    }
  }

  /** 상위를 제거한 뒤 쓸 패가 있을 때만 회수 자원에 가치를 부여합니다. 반환은 보장하지 않습니다. */
  public static DevelopmentRecovery development(
      View view, PlayFacts facts, SuitDevelopment plan, Card spent) {
    return development(view, facts, plan, spent, Set.of());
  }

  /** 계획한 개발에 쓸 카드는 이후 회수 수단으로 다시 계산하지 않습니다. */
  public static DevelopmentRecovery development(
      View view, PlayFacts facts, SuitDevelopment plan, Card spent, Set<Card> committed) {
    int future =
        (int) plan.held().stream().filter(c -> !c.equals(spent) && !committed.contains(c)).count();
    List<RecoveryRoute> routes = new ArrayList<>();
    if (!plan.canDevelop() || future == 0) return new DevelopmentRecovery(plan.suit(), 0, routes);
    Card mighty = Rules.mighty(view.contract().trump());
    boolean vulnerable =
        facts.cards().outsideCards().contains(Rules.gun(view.contract().trump()))
            && facts.locations().possibleHolders(Rules.gun(view.contract().trump())).stream()
                .anyMatch(seat -> !facts.teams().isAlly(seat))
            && !(view.hand().contains(mighty)
                && !mighty.equals(spent)
                && !committed.contains(mighty));
    for (Card card : view.hand()) {
      if (card.equals(spent) || committed.contains(card)) continue;
      if (card.equals(mighty)) routes.add(new RecoveryRoute(card, false, false, false));
      else if (card instanceof Joker && view.trickNumber().value() < 9)
        routes.add(
            new RecoveryRoute(
                card, false, vulnerable, facts.cards().outsideCards().contains(mighty)));
      else if (card instanceof StandardCard control
          && control.suit() != plan.suit()
          && facts.isSuitTop(control))
        routes.add(
            new RecoveryRoute(
                card,
                true,
                false,
                !facts.isMasterLead(
                    new mighty.game.action.StandardPlay((StandardCard) card, false))));
      else if (card instanceof StandardCard control
          && view.contract().trump().matches(control.suit())
          && new TrumpSurvival(view, facts).canPreserveWhenRuffing(control))
        routes.add(
            new RecoveryRoute(
                card,
                true,
                false,
                !facts.isMasterLead(
                    new mighty.game.action.StandardPlay((StandardCard) card, false))));
    }
    return new DevelopmentRecovery(plan.suit(), future, routes);
  }

  /** 확정 무문양과 남은 기루가 함께 지지하는 프렌드 간에 지는 점수를 처리합니다. */
  public static Optional<PlayDecision> supportedDevelopmentLead(
      View view, PlayFacts facts, List<Action> legal, PlayDecision selected) {
    if (view.role() != Role.DECLARER
        || !view.trick().isEmpty()
        || view.trickNumber().isFirst()
        || !(view.context().friendStatus() instanceof mighty.game.friend.RevealedFriend)
        || !(selected.action().card() instanceof StandardCard)) return Optional.empty();
    var continuation = new TrickContinuation(view, facts);
    return PlaySupport.ordinary(legal, view).stream()
        .filter(a -> a.card().points() > 0 && !facts.isSuitTop(a.card()))
        .filter(a -> !view.contract().trump().matches(((StandardCard) a.card()).suit()))
        .filter(
            a ->
                continuation
                    .alliedLeadAfter(a)
                    .filter(
                        o ->
                            o.ruff()
                                && !o.counterRisk()
                                && o.voidEvidence() != CardLocationInference.VoidEvidence.NONE
                                && facts.locations().remainingResources(o.ally()).trumps().minimum()
                                    > 0)
                    .isPresent())
        .max(Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()))
        .map(a -> new PlayDecision(a, "프렌드의 확정 무문양과 남은 간 수단으로 지는 점수를 회수하는 전개를 선택합니다."));
  }

  public static Optional<PlayDecision> preserveDevelopmentRecovery(
      View view, PlayFacts facts, List<Action> legal, PlayDecision selected) {
    if (view.role() == Role.DECLARER && !view.trick().isEmpty())
      return preserveReturnedRecovery(view, facts, legal, selected);
    if (view.role() == Role.DECLARER
        && view.trick().isEmpty()
        && !view.trickNumber().isFirst()
        && selected.action().card().equals(Rules.mighty(view.contract().trump()))) {
      for (Suit suit : Suit.values()) {
        if (suit == Rules.mighty(view.contract().trump()).suit()) continue;
        var plan = SuitDevelopment.analyze(view, facts, suit);
        if (!needsMightyAfterExtraction(view, facts, plan)) continue;
        var extract =
            legal.stream()
                .filter(a -> a instanceof JokerLead j && j.declaredSuit() == suit)
                .findFirst();
        if (extract.isPresent())
          return Optional.of(
              new PlayDecision(extract.get(), "조커를 개발에 쓰고 남을 방해 카드 뒤의 회수에 마이티를 남깁니다."));
      }
    }
    if (view.role() != Role.DECLARER
        || !view.trick().isEmpty()
        || view.trickNumber().isFirst()
        || !(selected.action().card() instanceof StandardCard top)
        || top.equals(Rules.mighty(view.contract().trump()))
        || !facts.isSuitTop(top)) return Optional.empty();
    for (Suit suit : Suit.values()) {
      if (suit == top.suit()) continue;
      var plan = SuitDevelopment.analyze(view, facts, suit);
      var before =
          development(view, facts, plan, plan.held().isEmpty() ? null : plan.probingCard());
      var after = development(view, facts, plan, top);
      var reliability =
          Comparator.comparing(RecoveryRoute::callVulnerable)
              .thenComparing(RecoveryRoute::canBeOvertaken)
              .thenComparing(RecoveryRoute::needsReturn);
      var beforeBest = before.routes().stream().min(reliability);
      var afterBest = after.routes().stream().min(reliability);
      long otherOperatingCards =
          view.hand().stream()
              .filter(
                  c ->
                      c instanceof StandardCard ordinary
                          && ordinary.suit() == top.suit()
                          && !c.equals(top))
              .count();
      boolean sole =
          beforeBest.isPresent()
              && (afterBest.isEmpty()
                  || reliability.compare(beforeBest.get(), afterBest.get()) < 0
                      && (!after.hasUsableRoute() || before.cardsToUse() > otherOperatingCards));
      if (!sole || before.cardsToUse() == 0) continue;
      var probe =
          legal.stream()
              .filter(a -> a.card().equals(plan.probingCard()))
              .filter(a -> !(a instanceof mighty.game.action.StandardPlay p) || !p.call())
              .findFirst();
      if (probe.isPresent()) {
        if (canDrawTrumpWithReserve(view, facts, top)) return Optional.empty();
        if (risksLastTrumpForSideTop(view, facts, top, probe.get())) continue;
        return Optional.of(
            new PlayDecision(
                probe.get(), "개발 후 사용할 패가 남아 있어 유일한 회수 후보를 먼저 소비하지 않고 방해 카드부터 확인합니다."));
      }
    }
    return Optional.empty();
  }

  private static Optional<PlayDecision> preserveReturnedRecovery(
      View view, PlayFacts facts, List<Action> legal, PlayDecision selected) {
    Card mighty = Rules.mighty(view.contract().trump());
    if (!selected.action().card().equals(mighty)
        || !view.hand().contains(Joker.INSTANCE)
        || !facts.teams().isAlly(view.trick().get(0).seat())) return Optional.empty();
    var ordinary =
        PlaySupport.ordinary(facts.winningActions(), view).stream()
            .filter(legal::contains)
            .filter(a -> ((StandardCard) a.card()).suit() == facts.conditions().leadSuit())
            .filter(a -> facts.isSecured(new PublicPlay(view.self(), a)))
            .min(Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()));
    if (ordinary.isEmpty()) return Optional.empty();
    for (Suit suit : Suit.values()) {
      if (suit == facts.conditions().leadSuit()) continue;
      var plan = SuitDevelopment.analyze(view, facts, suit);
      if (needsMightyAfterExtraction(view, facts, plan))
        return Optional.of(
            new PlayDecision(ordinary.get(), "일반 카드로 반환을 받고, 조커로 다른 문양을 개발한 뒤의 회수에 마이티를 남깁니다."));
    }
    return Optional.empty();
  }

  private static boolean needsMightyAfterExtraction(
      View view, PlayFacts facts, SuitDevelopment plan) {
    if (!view.hand().contains(Joker.INSTANCE)
        || !plan.canDevelop()
        || facts.resources().after(null, plan.suit()).maximumRounds() <= 1) return false;
    var after =
        development(
            view, facts, plan, Rules.mighty(view.contract().trump()), Set.of(Joker.INSTANCE));
    return after.routes().stream()
        .noneMatch(r -> !r.needsReturn() && !r.callVulnerable() && !r.canBeOvertaken());
  }

  private static boolean risksLastTrumpForSideTop(
      View view, PlayFacts facts, StandardCard sideTop, Action probe) {
    var trump = view.contract().trump();
    if (trump.matches(sideTop.suit())
        || !(probe.card() instanceof StandardCard card)
        || !trump.matches(card.suit())) {
      return false;
    }
    var trumps = facts.cards().trumps();
    // 상위 야당 기루를 확인하느라 자기 간 수단이 한 장 이하로 줄면 기존 사이드 탑을 우선합니다.
    return trumps.own().size() <= 2
        && trumps.outside().stream()
            .filter(other -> other.rank().value() > card.rank().value())
            .anyMatch(
                other ->
                    facts.locations().possibleHolders(other).stream()
                        .anyMatch(seat -> !facts.teams().isAlly(seat)));
  }

  private static boolean canDrawTrumpWithReserve(View view, PlayFacts facts, StandardCard lead) {
    var trumps = facts.cards().trumps();
    if (!view.contract().trump().matches(lead.suit())
        || trumps.own().stream().noneMatch(card -> !card.equals(lead))
        || !trumps.enemiesMayHold(facts)) {
      return false;
    }
    if (!(view.context().friendStatus() instanceof RevealedFriend friend)) {
      return true;
    }
    // 돌린 뒤에도 간 수단이 남더라도, 프렌드 쪽에 치우친 기루를 뽑느라 탑을 쓰지는 않습니다.
    return trumps.outside().stream()
        .map(card -> trumps.ownerProbabilities(card, facts))
        .filter(weights -> !weights.isEmpty())
        .anyMatch(
            weights -> {
              double allied = weights.getOrDefault(friend.seat(), 0.0);
              double opposing =
                  weights.entrySet().stream()
                      .filter(entry -> !entry.getKey().equals(friend.seat()))
                      .mapToDouble(Map.Entry::getValue)
                      .sum();
              return opposing >= allied;
            });
  }

  /** 간으로 회수한 바로 다음 선에서도 같은 카운팅을 읽어 조커 소진 계획을 실행합니다. */
  private static Optional<PlayDecision> afterRuff(View view, PlayFacts facts, List<Action> legal) {
    if (view.trickNumber().value() >= 10
        || view.context().history().isEmpty()
        || facts.cards().outsideCards().contains(Rules.mighty(view.contract().trump()))) {
      return Optional.empty();
    }
    var trumps = facts.cards().trumps();
    if (trumps.outside().size() != 1 || trumps.own().isEmpty() || !trumps.enemiesMayHold(facts)) {
      return Optional.empty();
    }
    var last = view.context().history().get(view.context().history().size() - 1);
    boolean ruffed =
        last.winner().equals(view.self())
            && !view.contract()
                .trump()
                .matches(
                    Rules.conditionsFor(
                            view.contract().trump(), last.number(), last.cards().get(0).action())
                        .leadSuit())
            && last.cards().stream()
                .anyMatch(
                    p ->
                        p.seat().equals(view.self())
                            && p.action().card() instanceof StandardCard c
                            && view.contract().trump().matches(c.suit()));
    int blocker = trumps.outside().get(0).rank().value();
    if (!ruffed || trumps.own().stream().noneMatch(c -> c.rank().value() < blocker)) {
      return Optional.empty();
    }
    return legal.stream()
        .filter(
            a ->
                a instanceof JokerLead lead && view.contract().trump().matches(lead.declaredSuit()))
        .findFirst()
        .map(a -> new PlayDecision(a, "간으로 회수한 뒤 조커컴으로 마지막 외부 상위를 소모합니다."));
  }

  public static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> legal) {
    if (view.trick().isEmpty()) {
      return afterRuff(view, facts, legal);
    }
    if (facts.allyWinning() || !view.hand().contains(Joker.INSTANCE)) {
      return Optional.empty();
    }
    var mighty = Rules.mighty(view.contract().trump());
    // 딸마는 조커로 보호하지 않습니다. 강제 문양을 지금 없애야 조커의 선택권이 남습니다.
    if (view.role() != Role.OPPOSITION
        && view.role() != Role.UNDETERMINED
        && facts.conditions().leadSuit() == mighty.suit()
        && view.hand().stream()
                .filter(c -> c instanceof StandardCard s && s.suit() == mighty.suit())
                .count()
            == 1) {
      var action =
          facts.winningActions().stream()
              .filter(legal::contains)
              .filter(a -> a.card().equals(mighty))
              .findFirst();
      if (action.isPresent()) {
        return action.map(a -> new PlayDecision(a, "딸마를 조커로 보호하지 않고 마이티로 회수해 다음 문양 선택권을 남깁니다."));
      }
    }
    if (view.trickNumber().value() >= 9 || facts.cards().outsideCards().contains(mighty)) {
      return Optional.empty();
    }
    var trumps = facts.cards().trumps();
    if (trumps.outside().size() != 1 || trumps.own().size() < 2) {
      return Optional.empty();
    }
    var ruff =
        RuffPlan.choose(view, facts, legal)
            .filter(a -> facts.isSecured(new PublicPlay(view.self(), a)));
    if (ruff.isEmpty()) {
      return Optional.empty();
    }
    var remaining = new ArrayList<>(trumps.own());
    remaining.remove(ruff.get().card());
    int outside = trumps.outside().get(0).rank().value();
    if (remaining.stream().noneMatch(c -> c.rank().value() < outside)) {
      return Optional.empty();
    }
    return ruff.map(a -> new PlayDecision(a, "일반 기루로 선을 회수하고 조커컴으로 마지막 외부 상위를 빼서 남은 기루를 살립니다."));
  }
}
